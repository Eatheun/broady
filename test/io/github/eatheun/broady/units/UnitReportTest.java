package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** The unit report text: the fields in the order they are given, and no value that holds an address. */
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

    @Test public void dropsAnIpAddress() {
        assertEquals("", UnitReport.text(fields("Board", "192.168.1.5")));
        assertEquals("", UnitReport.text(fields("Board", "unit at 10.0.0.1 over adb")));
    }

    @Test public void dropsAMacAddress() {
        assertEquals("", UnitReport.text(fields("Model", "AC:DE:FB:01:22:33")));
        assertEquals("", UnitReport.text(fields("Model", "ac-de-fb-01-22-33")));
    }

    @Test public void dropsAnEmailAddress() {
        assertEquals("", UnitReport.text(fields("Model", "me@example.com")));
        assertEquals("", UnitReport.text(fields("Model", "first.last+car@unit.example.org")));
    }

    @Test public void keepsValuesThatOnlyLookLikeAnAddress() {
        // A build name, a version and a screen size are not addresses, and the report is useless without them.
        assertEquals("Display: K2401.1905.00A\nScreen: 1280x720\nMemory: 1024 MB",
                UnitReport.text(fields("Display", "K2401.1905.00A", "Screen", "1280x720", "Memory", "1024 MB")));
    }
}