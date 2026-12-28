package dev.zsskayr.merlins_inferno.entity.courser;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** What the parts of a Courser write down all goes into one tag: no two of them may use the same name, or the later one wipes out the other. */
class CourserSaveTest {
    @Test void noTwoPartsWriteUnderTheSameName() throws IOException {
        Set<String> seen = new HashSet<>();
        for (String file : new String[]{"CourserEntity", "CourserBehaviour", "CourserHerd"}) {
            String code = Files.readString(Path.of("src/main/java/dev/zsskayr/merlins_inferno/entity/courser/" + file + ".java"));
            Set<String> here = new HashSet<>();
            var put = Pattern.compile("tag\\.put\\w*\\(\"(\\w+)\"").matcher(code);
            while (put.find()) {
                here.add(put.group(1));
                assertTrue(code.contains("tag.get") && Pattern.compile("(get\\w*|contains|hasUUID|readBlockPos)\\((tag, )?\"" + put.group(1) + "\"").matcher(code).find(), put.group(1) + " is never read");
            }
            for (String key : here) assertTrue(seen.add(key), file + " " + key);
        }
        assertTrue(seen.contains("CourserPack"));
    }
}
