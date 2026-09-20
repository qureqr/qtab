/* Optional real-server checks. Install mineflayer under run/clients before running this script. */
const fs = require('node:fs');
const path = require('node:path');
const { spawn } = require('node:child_process');
const { once } = require('node:events');
const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const mineflayer = require('../run/clients/node_modules/mineflayer');

const version = process.argv[2];
if (!['1.20.6', '1.21.11'].includes(version)) throw new Error('Use 1.20.6 or 1.21.11');
const root = path.resolve(__dirname, '..');
const directory = path.join(root, 'run', 'compatibility', version);
const port = version === '1.20.6' ? 25606 : 25611;
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
const clients = [];
const checks = [];
let output = '';
let stopped = false;
let server;

async function until(predicate, label, timeout = 15000) {
  const deadline = Date.now() + timeout;
  while (!predicate()) {
    if (Date.now() > deadline) throw new Error(`Timeout: ${label}`);
    await delay(100);
  }
}
function command(text) { server.stdin.write(`${text}\n`); }
function pass(label) { checks.push(label); console.log(`PASS ${version}: ${label}`); }

async function connect(username) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port, version, username, auth: 'offline', checkTimeoutInterval: 60000 });
  clients.push(bot);
  bot.messages = [];
  bot.on('messagestr', message => bot.messages.push(message));
  bot.on('error', error => console.log(`Client ${username}: ${error.message}`));
  bot.on('kicked', reason => console.log(`Kicked ${username}: ${JSON.stringify(reason)}`));
  await Promise.race([once(bot, 'spawn'), delay(30000).then(() => { throw new Error(`Login timeout: ${username}`); })]);
  return bot;
}

async function main() {
  fs.mkdirSync(path.join(directory, 'plugins'), { recursive: true });
  fs.writeFileSync(path.join(directory, 'ops.json'), '[]\n');
  fs.writeFileSync(path.join(directory, 'smoke-console.log'), '');
  fs.copyFileSync(path.join(root, 'build', 'libs', 'qchat.jar'), path.join(directory, 'plugins', 'qchat.jar'));
  fs.writeFileSync(path.join(directory, 'eula.txt'), 'eula=true\n');
  fs.writeFileSync(path.join(directory, 'server.properties'), [
    'server-ip=127.0.0.1', `server-port=${port}`, 'online-mode=false', 'enforce-secure-profile=false',
    'view-distance=2', 'simulation-distance=2', 'max-players=4', 'spawn-protection=0', 'allow-nether=false',
    'generate-structures=false', 'level-type=minecraft:flat', 'difficulty=peaceful', 'max-tick-time=60000',
    'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}',
    'sync-chunk-writes=false', 'enable-rcon=false', 'enable-query=false'
  ].join('\n') + '\n');
  server = spawn('java', ['-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-Xms256M', '-Xmx1024M', '-XX:ActiveProcessorCount=2', '-jar', 'paper.jar', 'nogui'],
    { cwd: directory, windowsHide: true, stdio: ['pipe', 'pipe', 'pipe'] });
  const capture = chunk => {
    const text = chunk.toString(); output += text;
    fs.appendFileSync(path.join(directory, 'smoke-console.log'), text);
    if (/QChat|Done \(|ERROR|Exception|Downloading/.test(text)) process.stdout.write(text);
  };
  server.stdout.on('data', capture); server.stderr.on('data', capture);
  server.on('exit', () => { stopped = true; });
  await until(() => /Done \(/.test(output) || stopped, 'server startup', 180000);
  assert(!stopped, 'Server exited before startup');
  assert(output.includes('[QChat]') && output.includes('3.0.0'), 'QChat was not enabled');
  pass('server startup and plugin enable');
  command('qchat refresh');
  command('qchat debug MissingPlayer');
  await delay(300);
  const alice = await connect('QChatAlice');
  const bob = await connect('QChatBob');
  command('tp QChatAlice 0 70 0'); command('tp QChatBob 300 70 0');
  command('gamemode creative @a');
  await delay(1500);

  alice.chat('smoke_local_far');
  await until(() => alice.messages.some(m => m.includes('smoke_local_far')), 'local echo');
  await delay(500);
  assert(!bob.messages.some(m => m.includes('smoke_local_far')));
  alice.chat('!smoke_global');
  await until(() => bob.messages.some(m => m.includes('smoke_global')), 'global chat');
  pass('local distance filtering and global delivery');
  command('tp QChatBob 2 70 0');
  await delay(300);
  alice.chat('smoke_local_near');
  await until(() => bob.messages.some(m => m.includes('smoke_local_near')), 'local chat after teleport');
  pass('teleport listener updates local audience');

  alice.chat('!');
  await until(() => alice.messages.some(m => m.includes('Напишите сообщение')), 'empty global feedback');
  alice.chat('/qchat reload');
  await until(() => alice.messages.some(m => m.includes('Недостаточно прав')), 'admin permission denial');
  pass('empty global rejection and command permissions');

  alice.chat('/qchat');
  await until(() => alice.currentWindow !== null, 'own menu');
  assert(alice.currentWindow.slots[13], 'Background category missing');
  alice.closeWindow(alice.currentWindow);
  command('op QChatAlice');
  await delay(1400);
  alice.chat('/qchat');
  await until(() => alice.currentWindow !== null, 'operator menu');
  const main = alice.currentWindow;
  await alice.clickWindow(13, 0, 0);
  await until(() => alice.currentWindow && alice.currentWindow !== main, 'background category');
  await alice.clickWindow(1, 0, 0);
  const playersFile = path.join(directory, 'plugins', 'QChat', 'players.yml');
  await until(() => fs.existsSync(playersFile) && fs.readFileSync(playersFile, 'utf8').includes('background: "admin_red"'), 'selection persisted');
  alice.closeWindow(alice.currentWindow);
  pass('GUI navigation, operator entitlements and persisted selection');

  const configFile = path.join(directory, 'plugins', 'QChat', 'config.yml');
  const originalConfig = fs.readFileSync(configFile, 'utf8');
  try {
    fs.writeFileSync(configFile, 'chat: [invalid\n');
    alice.chat('/qchat reload');
    await until(() => alice.messages.some(m => m.includes('Настройки не применены')), 'rejected reload');
    alice.chat('!smoke_after_rejected_reload');
    await until(() => bob.messages.some(m => m.includes('smoke_after_rejected_reload')), 'chat after rejected reload');
  } finally { fs.writeFileSync(configFile, originalConfig); }
  alice.chat('/qchat reload');
  await until(() => alice.messages.some(m => m.includes('Настройки и оформление обновлены')), 'valid reload');
  alice.chat('!smoke_after_reload');
  await until(() => bob.messages.some(m => m.includes('smoke_after_reload')), 'chat after reload');
  assert.equal(bob.messages.filter(m => m.includes('smoke_after_reload')).length, 1, 'Duplicate chat listeners');
  pass('invalid reload preserves chat; successful reload sends one message');
  command('qchat debug QChatAlice');
  await delay(300);
  assert(output.includes('admin_red'), 'Diagnostic command did not report saved style');
  pass('console diagnostics');
}

(async () => {
  let failure;
  try { await main(); } catch (error) { failure = error; console.error(error); }
  for (const client of clients) client.quit();
  if (server && !stopped) {
    command('stop');
    try { await until(() => stopped, 'graceful shutdown', 30000); }
    catch (error) { server.kill(); failure ??= error; }
  }
  if (!failure) {
    assert(output.includes('Disabling QChat'), 'Plugin disable not observed');
    pass('graceful plugin disable and server stop');
  }
  const jarSha256 = createHash('sha256').update(fs.readFileSync(path.join(directory, 'plugins', 'qchat.jar'))).digest('hex');
  fs.writeFileSync(path.join(directory, 'smoke-result.json'), JSON.stringify({
    version, testedAt: new Date().toISOString(), jarSha256, checks, error: failure?.stack ?? null
  }, null, 2));
  process.exit(failure ? 1 : 0);
})();
