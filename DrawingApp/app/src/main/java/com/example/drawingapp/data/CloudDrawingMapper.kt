/**
 * File:         CloudDrawingMapper.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   Converts between Firestore documents (maps) and CloudDrawing / SharedDrawing.
 *
 * Notes:
 *   - Plain Kotlin (no Firebase classes) so it's easy to unit test
 *   - Never throws: a document with missing fields is skipped (returns null)
 *
 * TODO(Serena):
 *   - fun toMap(drawing: CloudDrawing): Map<String, Any>
 *   - fun toCloudDrawing(id: String, data: Map<String, Any?>): CloudDrawing?
 *   - Same two functions for SharedDrawing
 *   - Lowercase and trim emails so sharing matches regardless of capitals
 */
package com.example.drawingapp.data

