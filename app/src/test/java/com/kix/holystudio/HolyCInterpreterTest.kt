package com.kix.holystudio

import org.junit.Assert.assertEquals
import org.junit.Test

class HolyCInterpreterTest {
    @Test fun runsMainAndPrintsFormattedValues() {
        val result = HolyCInterpreter().run(
            """U0 Main() {
                "Hello HolyC!\n";
                I64 value = 10;
                "Number: %d\n", value;
            }"""
        )
        assertEquals("Hello HolyC!\nNumber: 10\n", result)
    }

    @Test fun supportsWhileLoopsAndArithmetic() {
        val result = HolyCInterpreter().run(
            """U0 Main() {
                I64 i = 0;
                while (i < 3) {
                    "Loop: %d\n", i;
                    i++;
                }
            }"""
        )
        assertEquals("Loop: 0\nLoop: 1\nLoop: 2\n", result)
    }

    @Test fun supportsIfElseAndForLoops() {
        val result = HolyCInterpreter().run(
            """U0 Main() {
                I64 value = 4;
                if (value == 4) { "OK\n"; } else { "BAD\n"; }
                for (I64 i = 0; i < 2; i++) { "F%d ", i; }
            }"""
        )
        assertEquals("OK\nF0 F1 ", result)
    }
}
