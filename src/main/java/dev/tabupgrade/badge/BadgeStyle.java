package dev.tabupgrade.badge;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.TextColor;
import java.util.Map;
public record BadgeStyle(String id,Key font,String leftGlyph,Map<Integer,String> middleGlyphs,String rightGlyph,int leftWidth,int rightWidth,int paddingLeft,int paddingRight,TextColor textColor){public BadgeStyle{middleGlyphs=Map.copyOf(middleGlyphs);}}
