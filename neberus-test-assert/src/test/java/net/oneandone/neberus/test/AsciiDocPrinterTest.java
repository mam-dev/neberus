package net.oneandone.neberus.test;

import net.oneandone.neberus.print.AsciiDocPrinter;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AsciiDocPrinterTest {

    @Test
    public void iconsUseFontMarkupWithoutFallbackText() {
        AsciiDocPrinter printer = new AsciiDocPrinter();

        assertEquals("<div class=\"paragraph\">\n"
                + "<p><span class=\"icon fas fa-check\"><i class=\"fa fa-check\"></i></span></p>\n"
                + "</div>", printer.print("icon:check[role=fas fa-check]"));
        assertEquals("<div class=\"paragraph\">\n"
                + "<p><span class=\"icon\"><i class=\"fa fa-check\"></i></span></p>\n"
                + "</div>", printer.print("icon:check[]"));
    }
}
