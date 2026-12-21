package com.johnnyelectronicgear.workoutlog

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightAlert
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import com.thelightphone.toolmanager.UploadSpec

@EntryPoint
object ToolEntryPoint : LightEntryPoint {

    /** the rest timer's alert: rest is over (0.6.0) */
    override suspend fun onAlert(alert: LightAlert): Boolean {
        if (alert.id == RestTimer.ALERT_ID) RestTimer.onAlert(alert) else alert.dismiss()
        return true
    }

    /** What Workout Log shows in the Tool Manager in your computer's browser. */
    override fun getToolManagerManifest(): ClientToolManifest = ClientToolManifest(
        title = APP_NAME,
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Export",
                    path = Exports.DIR,
                    headerText = "Your programs and workout log as CSV (for spreadsheets) and Markdown. " +
                        "Updated every time something changes in $APP_NAME.",
                ),
                readOnly = true,
                canBeBackedUp = true,
            ),
            ClientLeafNode(
                UploadSpec(
                    label = "Import",
                    path = Imports.DIR,
                    headerText = "Upload a CSV in the same format as programs.csv or workout-log.csv. " +
                        "$APP_NAME adds it the next time you open the tool.",
                    buttonText = "Upload CSV",
                ),
            ),
        ),
    )
}
