package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** The unit report text: the fields in the order they are given, and a build display without its build user. */
public class UnitReportTest {

    private static List<UnitReport.Field> fields(String... labelValue) {
        List<UnitReport.Field> f = new ArrayList<>();
        for (int i = 0; i + 1 < labelValue.length; i += 2) f.add(new UnitReport.Field(labelValue[i], labelValue[i + 1]));
        return f;
    }

    @Test public void writesEveryFieldOnItsOwnLine() {
        assertEquals("Maker: ACME\nModel: K2401",
                UnitReport.text(fields("Maker", "ACME", "Model", "K2401")));
    }

    @Test public void leavesOutFieldsWithNoValueOrNoLabel() {
        assertEquals("Model: K2401", UnitReport.text(fields("Maker", "", "Model", " K2401 ", "Board", null,
                "", "ACME", "   ", "xyz")));
    }

    @Test public void noFieldsIsNoText() {
        assertEquals("", UnitReport.text(new ArrayList<UnitReport.Field>()));
    }

    @Test public void keepsAVersionThatLooksLikeAnAddress() {
        assertEquals("Display: K2401-10.1.2.3\nScreen: 1280x720\nMemory: 1024 MB",
                UnitReport.text(fields("Display", "K2401-10.1.2.3", "Screen", "1280x720", "Memory", "1024 MB")));
    }

    @Test public void theBuildDisplayLosesItsBuildUser() {
        // The two forms Android gives a build with the default build number: userdebug/eng, and user with test keys.
        assertEquals("k2401-userdebug 7.1.2 NJH47F eng.20180101.123456 test-keys",
                UnitReport.display("k2401-userdebug 7.1.2 NJH47F eng.john.20180101.123456 test-keys"));
        assertEquals("NJH47F.eng.20180101.123456 test-keys",
                UnitReport.display("NJH47F.eng.john.20180101.123456 test-keys"));
        assertEquals("eng.20180101", UnitReport.display("eng.first.last-1.20180101"));
        assertEquals("NJH47F eng", UnitReport.display("NJH47F eng.john"));
    }

    @Test public void aBuildDisplayWithoutABuildUserIsKept() {
        assertEquals("K2401.1905.00A", UnitReport.display("K2401.1905.00A"));
        assertEquals("aosp_arm-eng 7.1.2 NJH47F 4125 dev-keys",
                UnitReport.display("aosp_arm-eng 7.1.2 NJH47F 4125 dev-keys"));
    }
}
