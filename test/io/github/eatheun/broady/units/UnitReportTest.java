package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** The unit report text: the fields in the order they are given, with no address and no build user in a value. */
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

    @Test public void masksAnIpAddressAndKeepsTheRestOfTheValue() {
        assertEquals("Display: K2401-[removed]", UnitReport.text(fields("Display", "K2401-10.1.2.3")));
        assertEquals("Board: unit at [removed] over adb",
                UnitReport.text(fields("Board", "unit at 192.168.1.50 over adb")));
        assertEquals("Model: K2401_[removed]_v2", UnitReport.text(fields("Model", "K2401_192.168.1.5_v2")));
        assertEquals("Board: [removed] [removed]", UnitReport.text(fields("Board", "255.255.255.255 192.168.001.005")));
    }

    @Test public void masksAMacAddressAndKeepsTheRestOfTheValue() {
        assertEquals("Model: K2401 [removed] rev2", UnitReport.text(fields("Model", "K2401 AC:DE:FB:01:22:33 rev2")));
        assertEquals("Device: wlan_[removed]", UnitReport.text(fields("Device", "wlan_ac-de-fb-01-22-33")));
    }

    @Test public void masksAnEmailAddressAndKeepsTheRestOfTheValue() {
        assertEquals("Maker: ACME ([removed])", UnitReport.text(fields("Maker", "ACME (me@example.com)")));
        assertEquals("Maker: ACME [removed] Ltd",
                UnitReport.text(fields("Maker", "ACME first.last+car@unit.my-car.example.org Ltd")));
        assertEquals("Maker: [removed]", UnitReport.text(fields("Maker", "10.0.0.1@example.com")));
    }

    @Test public void aValueThatIsOnlyAnAddressIsOnlyTheMask() {
        assertEquals("Board: [removed]\nModel: [removed]\nMaker: [removed]",
                UnitReport.text(fields("Board", "10.0.0.1", "Model", "AC:DE:FB:01:22:33", "Maker", "me@example.com")));
    }

    @Test public void masksEveryAddressInAValue() {
        assertEquals("Display: [removed] and [removed]",
                UnitReport.text(fields("Display", "10.0.0.1 and AC:DE:FB:01:22:33")));
    }

    @Test public void aValueWithNoAddressIsKept() {
        assertEquals("Display: K2401.1905.00A\nBuild: K2401-2018-01-01-12-34-56\nAndroid: 7.1.2\nScreen: 1280x720",
                UnitReport.text(fields("Display", "K2401.1905.00A", "Build", "K2401-2018-01-01-12-34-56",
                        "Android", "7.1.2", "Screen", "1280x720")));
        // Four parts, but one is past 255, so it is a version and not an address.
        assertEquals("Display: V8.1.20.512\nBoard: K2401_V2.0.1.300",
                UnitReport.text(fields("Display", "V8.1.20.512", "Board", "K2401_V2.0.1.300")));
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
