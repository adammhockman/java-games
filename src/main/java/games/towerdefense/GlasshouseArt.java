package games.towerdefense;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/** Hand-drawn sprites in a shared 100-unit cell, scaled by the board and the seed catalogue. */
final class GlasshouseArt {
    static final Color INK = new Color(0x0B2225), BRASS = new Color(0xC39D68);
    static final Color MINT = new Color(0xA7EAC4), ICE = new Color(0xA3E5FF);
    static final Color GOLD = new Color(0xFFCF70);
    private static final Color STEM = new Color(0x5D9C80);

    private GlasshouseArt() {}

    static Color color(Glasshouse.Plant plant) {
        return switch (plant) { case THORN -> MINT; case FROST -> ICE; case SUN -> GOLD; };
    }

    static void line(Graphics2D g, float width, Color color) {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
    }

    static void glow(Graphics2D g, double x, double y, double radius, Color color, int alpha) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) radius, new float[]{0, 1},
                new Color[]{new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha),
                        new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
    }

    /** Paints a veined botanical leaf pointing up from its stem at the origin. */
    private static void leaf(Graphics2D source, double x, double y, double angle, double length, double width, Color color) {
        Graphics2D g = (Graphics2D) source.create();
        g.translate(x, y);
        g.rotate(angle);
        Path2D shape = new Path2D.Double();
        shape.moveTo(0, 0);
        shape.quadTo(-width, -length * .50, 0, -length);
        shape.quadTo(width, -length * .67, 0, 0);
        g.setColor(color);
        g.fill(shape);
        line(g, 1.35f, new Color(228, 255, 210, 105));
        g.drawLine(0, -2, 0, (int) (-length * .80));
        g.dispose();
    }

    /** Renders the three weapons with individual silhouettes and directional barrels. */
    static void plant(Graphics2D source, Glasshouse.Plant plant, double angle) {
        Graphics2D g = (Graphics2D) source.create();
        g.setColor(new Color(5, 18, 20, 160));
        g.fillOval(-36, -25, 74, 67);
        g.setColor(new Color(0x294745));
        g.fillOval(-32, -32, 64, 64);
        line(g, 2.4f, BRASS);
        g.drawOval(-32, -32, 64, 64);
        g.setColor(new Color(0x172F31));
        g.fillOval(-26, -26, 52, 52);
        for (int i = 0; i < 3; i++)
            leaf(g, 0, 0, i * 2.09 + angle, 32, 13, i == 1 ? STEM : new Color(0x366A59));
        g.rotate(angle + Math.PI / 2);
        switch (plant) {
            case THORN -> {
                leaf(g, -1, 3, -.58, 36, 15, new Color(0x6CAB79));
                leaf(g, 1, 3, .58, 36, 15, new Color(0x77B18A));
                leaf(g, 0, 7, 0, 48, 12, new Color(0xBBE5A7));
                line(g, 3, new Color(0x3C6B53));
                g.drawLine(0, 1, 0, -28);
            }
            case FROST -> {
                for (int i = -1; i <= 1; i++) {
                    Graphics2D bell = (Graphics2D) g.create();
                    bell.rotate(i * .72);
                    line(bell, 3, new Color(0x7CBDAD));
                    bell.drawLine(0, 7, 0, -18);
                    Path2D shape = new Path2D.Double();
                    shape.moveTo(-3, -9);
                    shape.quadTo(-12, -17, -12, -29);
                    shape.quadTo(-5, -24, 0, -32);
                    shape.quadTo(6, -24, 12, -29);
                    shape.quadTo(10, -14, 3, -9);
                    shape.closePath();
                    bell.setPaint(new GradientPaint(-8, -10, new Color(0x518B9D), 7, -33, ICE));
                    bell.fill(shape);
                    bell.setColor(new Color(0xE9FFFF));
                    bell.fillOval(-3, -29, 6, 6);
                    bell.dispose();
                }
            }
            case SUN -> {
                for (int i = 0; i < 8; i++)
                    leaf(g, 0, 0, i * Math.PI / 4, i % 2 == 0 ? 34 : 28, 13,
                            i % 2 == 0 ? new Color(0xF5BD68) : new Color(0xDD8853));
                g.setColor(new Color(0x9D592D));
                g.fillOval(-13, -13, 26, 26);
                glow(g, 0, 0, 23, GOLD, 210);
                g.setColor(new Color(0xFFF3AD));
                g.fillOval(-6, -6, 12, 12);
            }
        }
        g.dispose();
    }

    static void planter(Graphics2D g, int seed) {
        g.setColor(new Color(0x162E31));
        g.fillRoundRect(-36, -31, 72, 68, 23, 23);
        line(g, 2, new Color(0x80896B));
        g.drawRoundRect(-35, -33, 70, 66, 23, 23);
        for (int i = 0; i < 8; i++) {
            double a = i * 2.39 + seed;
            leaf(g, Math.cos(a) * 9, Math.sin(a) * 8, a, 18 + (i % 4) * 3, 9,
                    i % 2 == 0 ? new Color(0x456E5B) : new Color(0x63896B));
        }
    }

    static void gate(Graphics2D g) {
        g.setColor(new Color(0x15282C));
        g.fillRoundRect(-27, -42, 47, 84, 17, 17);
        line(g, 3, BRASS);
        g.drawRoundRect(-27, -42, 47, 84, 17, 17);
        line(g, 2, new Color(0x67817A));
        for (int y = -27; y < 30; y += 9) g.drawLine(-21, y, 13, y);
        for (int x = -8; x <= 6; x += 14) {
            line(g, 4, new Color(0xC9CF99));
            g.drawPolyline(new int[]{x - 5, x + 4, x - 5}, new int[]{-9, 0, 9}, 3);
        }
    }

    static void heart(Graphics2D g, double pulse) {
        glow(g, 0, 0, 54, pulse > 0 ? new Color(0xFF8D74) : GOLD, 170);
        g.setColor(new Color(0x4B5544));
        g.fillOval(-34, -32, 68, 64);
        line(g, 2, BRASS);
        g.drawOval(-34, -32, 68, 64);
        for (int i = 0; i < 9; i++) leaf(g, 0, 3, i * Math.PI * 2 / 9, 36, 13, new Color(0x7AA98B));
        for (int i = 0; i < 7; i++) leaf(g, 0, 0, i * Math.PI * 2 / 7 + .12, 27, 14, new Color(0xEFB882));
        for (int i = 0; i < 5; i++) leaf(g, 0, 0, i * Math.PI * 2 / 5, 18, 10, new Color(0xFFE4AC));
        g.setColor(new Color(0xFFF8B3));
        g.fillOval(-7, -7, 14, 14);
    }

    /** Six geared legs move out of phase with their neighbors; shell and antennae follow heading. */
    static void beetle(Graphics2D g, Glasshouse.Beetle beetle) {
        g.rotate(beetle.angle);
        double scale = switch (beetle.species) { case COPPER -> .92; case SKIMMER -> .76; case STAG -> 1.14; };
        g.scale(scale, scale);
        g.setColor(new Color(5, 13, 20, 145));
        g.fillOval(-27, -15, 57, 37);
        Color shell = switch (beetle.species) {
            case COPPER -> new Color(0xDE8A63); case SKIMMER -> new Color(0xA9A2E0); case STAG -> new Color(0xCF7554);
        };
        if (beetle.chill > 0) shell = new Color(0xA0D9E9);
        if (beetle.flash > 0) shell = new Color(0xFFE8AD);
        for (int side : new int[]{-1, 1}) {
            for (int i = -1; i <= 1; i++) {
                int stride = (int) (4 * Math.sin(beetle.travel * 16 + (i + 1 + side / 2.0) * Math.PI));
                line(g, 3.2f, BRASS);
                g.drawPolyline(new int[]{i * 9, i * 12 + stride, i * 14 + stride - 4},
                        new int[]{side * 9, side * 20, side * 25}, 3);
            }
            line(g, 2.4f, shell);
            g.drawPolyline(new int[]{17, 28, 34}, new int[]{side * 4, side * 5, side * 13}, 3);
        }
        g.setColor(new Color(0x614740));
        g.fillOval(10, -12, 23, 24);
        g.setPaint(new GradientPaint(-19, -15, shell.brighter(), 10, 16, shell.darker()));
        g.fillOval(-28, -17, 51, 34);
        line(g, 2.2f, new Color(0x5A4240));
        g.drawOval(-28, -17, 51, 34);
        g.drawLine(-24, 0, 16, 0);
        for (int x = -16; x < 15; x += 10) {
            g.setColor(new Color(0xF7D996));
            g.fillOval(x, -11, 4, 4);
            g.fillOval(x, 7, 4, 4);
        }
        g.setColor(new Color(0xFCF1AE));
        g.fillOval(24, -7, 4, 4);
        g.fillOval(24, 4, 4, 4);
        if (beetle.species == Glasshouse.Species.STAG) {
            line(g, 3.6f, BRASS);
            for (int side : new int[]{-1, 1})
                g.drawPolyline(new int[]{25, 38, 42}, new int[]{side * 7, side * 10, side * 4}, 3);
        }
    }
}
