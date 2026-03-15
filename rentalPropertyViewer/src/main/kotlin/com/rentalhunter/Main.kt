package com.rentalhunter

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.rentalhunter.db.ListingDatabase
import com.rentalhunter.ui.App
import com.rentalhunter.ui.ListingViewModel
import java.io.File
import javax.swing.JFileChooser
import javax.swing.JOptionPane

fun main() = application {
    // Resolve database path
    val dbPath = resolveDbPath()

    if (dbPath == null) {
        JOptionPane.showMessageDialog(
            null,
            "No database found. Run the scraper first:\n\n" +
                "cd ~/rental-hunter/scraper\n" +
                "python scrape.py\n\n" +
                "Then relaunch this app.",
            "Rental Hunter",
            JOptionPane.WARNING_MESSAGE,
        )
        exitApplication()
        return@application
    }

    val db = ListingDatabase(dbPath)
    val viewModel = ListingViewModel(db)

    val windowState = rememberWindowState(
        size = DpSize(1280.dp, 800.dp),
        position = WindowPosition(Alignment.Center),
    )

    Window(
        onCloseRequest = {
            viewModel.dispose()
            exitApplication()
        },
        title = "Rental Hunter",
        state = windowState,
    ) {
        App(viewModel)
    }
}

/**
 * Try to find the SQLite database.
 * Checks common locations relative to the project structure.
 */
private fun resolveDbPath(): String? {
    val candidates = listOf(
        // Relative to project root (when running from desktop-app/)
        "../data/rentals.db",
        // Absolute home path
        "${System.getProperty("user.home")}/rental-hunter/data/rentals.db",
        // Current working directory
        "data/rentals.db",
        // Explicit env variable
        System.getenv("RENTAL_HUNTER_DB"),
    )

    for (candidate in candidates) {
        if (candidate != null && File(candidate).exists()) {
            return File(candidate).absolutePath
        }
    }

    // Last resort: ask the user
    val chooser = JFileChooser().apply {
        dialogTitle = "Select rentals.db"
        fileFilter = javax.swing.filechooser.FileNameExtensionFilter("SQLite Database", "db")
        currentDirectory = File(System.getProperty("user.home"))
    }

    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile.absolutePath
    } else {
        null
    }
}
