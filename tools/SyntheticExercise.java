import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Generate the test-only image locally; never import a user file or embed the correct answer. */
class SyntheticExercise {
    public static void main(String[] args) throws Exception {
        var image = new BufferedImage(800, 1200, BufferedImage.TYPE_INT_RGB);
        var page = image.createGraphics();
        try {
            page.setColor(Color.WHITE);
            page.fillRect(0,0,800,1200);
            page.setColor(Color.GRAY);
            page.setFont(new Font("SansSerif", Font.PLAIN, 28));
            page.drawString("09:41      Practice   /   Lesson 8       Wi-Fi",40,80);
            page.drawString("Back                       Page 6 / 9                Next",40,1120);
            page.setColor(Color.BLACK);
            page.setFont(new Font("SansSerif", Font.BOLD, 66));
            page.drawString("14 + 9 = ?",206,580);
        } finally { page.dispose(); }
        var out = new File("app/src/test/resources/lumi-vision-qa.jpg");
        out.getParentFile().mkdirs();
        if (!ImageIO.write(image, "jpg", out)) throw new IllegalStateException("No JPEG writer");
    }
}
