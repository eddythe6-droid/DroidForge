package ru.droidforge.ui

import ru.droidforge.data.ApkReport

/** Holds the most recent report while navigating between Compose destinations. */
object CurrentReport {
    @Volatile var value: ApkReport? = null
}
