import io.github.fiftieshousewife.undertest.lessons.video.maps.TestMap;
import io.github.fiftieshousewife.undertest.lessons.video.maps.TestMaps;
import java.nio.file.Files;
import java.nio.file.Path;

// Draws each view of a test map as an SVG file beside it, <map>-<view>.svg, with under-test-lessons' renderer on the
// class path (see AGENTS.md).
public class RenderMaps {
    public static void main(String[] args) throws Exception {
        for (String arg : args) {
            Path file = Path.of(arg);
            TestMap map = TestMaps.read(file);
            for (var view : map.views()) {
                String figure = TestMaps.figure(map, view.getName());
                String svg = figure.substring(figure.indexOf("<svg"), figure.indexOf("</svg>") + 6);
                if (!svg.contains("xmlns=")) svg = svg.replaceFirst("<svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"");
                String name = file.getFileName().toString().replace(".map", "") + "-"
                        + view.getName().toLowerCase().replaceAll("[^a-z0-9]+", "-") + ".svg";
                Files.writeString(file.resolveSibling(name), svg + "\n");
                System.out.println(name);
            }
        }
    }
}
