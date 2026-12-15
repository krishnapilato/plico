package com.khovakrishnapilato.pixelpaper.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class CreditsTest {
    @Test
    fun aLicenseIsBrokenAgainByThePhone() {
        val printed = """
            |Ink
            |Copyright 2026 Someone
            |
            |   1. Permission is hereby granted, free of charge, to any person obtaining
            |      a copy of this software.
        """.trimMargin()
        assertEquals(
            "Ink\nCopyright 2026 Someone\n\n" +
                "1. Permission is hereby granted, free of charge, to any person obtaining a copy of this software.",
            printed.reflowed(),
        )
    }
}
