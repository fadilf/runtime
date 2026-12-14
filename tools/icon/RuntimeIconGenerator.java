import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class RuntimeIconGenerator {
    public static void main(String[] args) throws Exception {
        render(new File("app/src/main/res/mipmap-mdpi/ic_launcher.png"), 48);
        render(new File("app/src/main/res/mipmap-hdpi/ic_launcher.png"), 72);
        render(new File("app/src/main/res/mipmap-xhdpi/ic_launcher.png"), 96);
        render(new File("app/src/main/res/mipmap-xxhdpi/ic_launcher.png"), 144);
        render(new File("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"), 192);
        render(new File("app/src/main/res/mipmap-mdpi/ic_launcher_round.png"), 48);
        render(new File("app/src/main/res/mipmap-hdpi/ic_launcher_round.png"), 72);
        render(new File("app/src/main/res/mipmap-xhdpi/ic_launcher_round.png"), 96);
        render(new File("app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png"), 144);
        render(new File("app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png"), 192);
        render(new File("tools/icon/runtime_icon_preview.png"), 1024);
    }

    private static void render(File file, int size) throws Exception {
        file.getParentFile().mkdirs();
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = size / 108.0;
        g.scale(s, s);

        GradientPaint bg = new GradientPaint(0, 0, new Color(0x0F172A), 108, 108, new Color(0x312E81));
        g.setPaint(bg);
        g.fill(new Rectangle2D.Double(0, 0, 108, 108));

        g.setPaint(new Color(0x172554));
        g.fill(new RoundRectangle2D.Double(18, 18, 72, 72, 14, 14));
        g.setPaint(new Color(0x1E3A8A));
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.72f));
        g.fill(new RoundRectangle2D.Double(24, 25, 60, 58, 10, 10));
        g.setComposite(AlphaComposite.SrcOver);

        g.setPaint(new Color(0x8B5CF6));
        g.fill(new RoundRectangle2D.Double(32, 66, 12, 12, 4, 4));
        g.setPaint(new Color(0x22D3EE));
        g.fill(new RoundRectangle2D.Double(48, 55, 12, 23, 4, 4));
        g.setPaint(new Color(0xA78BFA));
        g.fill(new RoundRectangle2D.Double(64, 44, 12, 34, 4, 4));

        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new Color(0x67E8F9));
        g.draw(new Arc2D.Double(34, 18, 40, 40, -175, 275, Arc2D.OPEN));
        g.setPaint(new Color(0xC4B5FD));
        g.draw(new Arc2D.Double(34, 18, 40, 40, 65, 80, Arc2D.OPEN));

        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(Color.WHITE);
        g.draw(new Line2D.Double(54, 38, 54, 27));
        g.draw(new Line2D.Double(54, 38, 64, 43));
        g.fill(new Ellipse2D.Double(50, 34, 8, 8));

        Path2D spark = new Path2D.Double();
        spark.moveTo(79, 27); spark.lineTo(82, 34); spark.lineTo(89, 37); spark.lineTo(82, 40);
        spark.lineTo(79, 47); spark.lineTo(76, 40); spark.lineTo(69, 37); spark.lineTo(76, 34);
        spark.closePath();
        g.setPaint(new Color(0xFDE68A));
        g.fill(spark);

        g.dispose();
        ImageIO.write(image, "png", file);
    }
}
