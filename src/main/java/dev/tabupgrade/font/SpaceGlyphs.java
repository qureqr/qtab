package dev.tabupgrade.font;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
public final class SpaceGlyphs {
 private final Key font; private final Map<Integer,String> positive,negative; private final Map<Integer,Component> cache=new ConcurrentHashMap<>();
 public SpaceGlyphs(Key font,Map<Integer,String> positive,Map<Integer,String> negative){this.font=font;this.positive=Map.copyOf(positive);this.negative=Map.copyOf(negative);}
 public Component positiveSpace(int p){return space(Math.abs(p));} public Component negativeSpace(int p){return space(-Math.abs(p));}
 public Component space(int p){if(p< -256||p>256)throw new IllegalArgumentException("Space must be within -256..256");return cache.computeIfAbsent(p,this::build);}
 private Component build(int p){Map<Integer,String> m=p<0?negative:positive;int n=Math.abs(p);StringBuilder s=new StringBuilder();for(int b=128;b>=1;b>>=1)if((n&b)!=0){if(!m.containsKey(b))throw new IllegalStateException("Missing glyph "+b);s.append(m.get(b));}return Component.text(s.toString()).font(font).color(NamedTextColor.WHITE).decoration(TextDecoration.BOLD,false).decoration(TextDecoration.ITALIC,false).decoration(TextDecoration.UNDERLINED,false).decoration(TextDecoration.STRIKETHROUGH,false).decoration(TextDecoration.OBFUSCATED,false);}
}
