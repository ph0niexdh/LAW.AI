package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log

object PdfHelper {
    private const val TAG = "PdfHelper"

    /**
     * Renders PDF pages into a list of Bitmaps.
     * Limits to [maxPages] (typically 1 to 3) to protect memory and reduce payload latency.
     */
    fun renderPdfPages(context: Context, pdfUri: Uri, maxPages: Int = 3): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null

        try {
            pfd = context.contentResolver.openFileDescriptor(pdfUri, "r")
            if (pfd != null) {
                renderer = PdfRenderer(pfd)
                val pageCount = minOf(renderer.pageCount, maxPages)
                for (i in 0 until pageCount) {
                    val page = renderer.openPage(i)
                    
                    // Restrict dimensions for fast upload and low token costs
                    val targetWidth = 1000
                    val aspectRatio = page.height.toFloat() / page.width.toFloat()
                    val targetHeight = (targetWidth * aspectRatio).toInt()

                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    
                    // Set white background (PDFs by default might be black/transparent in canvas rendering)
                    bitmap.eraseColor(Color.WHITE)
                    
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap)
                    page.close()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error rendering PDF pages: ${e.message}", e)
        } finally {
            try {
                renderer?.close()
                pfd?.close()
            } catch (ex: Exception) {
                Log.e(TAG, "Error closing PDF resources", ex)
            }
        }
        return bitmaps
    }

    /**
     * Extracts basic filename from Uri
     */
    fun getFileName(context: Context, uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    val columnIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (columnIndex != -1) {
                        result = cursor.getString(columnIndex)
                    }
                }
            } finally {
                cursor?.close()
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/')
            if (cut != null && cut != -1) {
                result = result.substring(cut + 1)
            }
        }
        return result ?: "legal_document.pdf"
    }
}
