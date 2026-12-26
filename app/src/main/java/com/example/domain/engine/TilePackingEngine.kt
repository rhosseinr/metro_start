package com.example.domain.engine

import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import java.util.UUID

/**
 * Pure, deterministic, unit-testable Windows 10 Mobile Start grid packing engine.
 *
 * Implements row-based first-fit 2D bin packing:
 * - Grid width is expressed in base 1x1 unit columns (`unitColumns` = 6 for 3-col mode, 8 for 4-col mode).
 * - Tiles are placed in `sortOrder` sequence at the top-most, left-most free `(row, col)` rectangle
 *   that fits `(colSpan, rowSpan)` without overlap.
 * - Smaller tiles automatically tuck into gaps left by larger tiles, matching Windows 10 Mobile's
 *   tight reflow behavior whenever tiles are dragged, resized, pinned, unpinned, or grouped into folders.
 */
object TilePackingEngine {

    /**
     * Packs [items] tightly into a grid of width [unitColumns], returning updated [TileItem]s
     * with freshly computed `(row, col)` coordinates and normalized `sortOrder`.
     */
    fun pack(items: List<TileItem>, unitColumns: Int): List<TileItem> {
        require(unitColumns >= 2) { "unitColumns must be at least 2" }
        val sorted = items.sortedWith(compareBy<TileItem> { it.sortOrder }.thenBy { it.row }.thenBy { it.col })
        val occupancy = mutableListOf<BooleanArray>()
        val result = ArrayList<TileItem>(sorted.size)

        for ((index, item) in sorted.withIndex()) {
            val colSpan = item.size.colSpan.coerceAtMost(unitColumns)
            val rowSpan = item.size.rowSpan
            val (placedRow, placedCol) = findFirstFit(occupancy, unitColumns, colSpan, rowSpan)
            markOccupied(occupancy, placedRow, placedCol, colSpan, rowSpan)
            result.add(
                item.copy(
                    row = placedRow,
                    col = placedCol,
                    sortOrder = index
                )
            )
        }
        return result
    }

    /**
     * Moves tile [draggedId] toward grid cell ([targetRow], [targetCol]) and reflows all tiles tightly.
     */
    fun moveAndReflow(
        items: List<TileItem>,
        draggedId: String,
        targetRow: Int,
        targetCol: Int,
        unitColumns: Int
    ): List<TileItem> {
        val currentPacked = pack(items, unitColumns)
        val dragged = currentPacked.find { it.id == draggedId } ?: return currentPacked
        val others = currentPacked.filterNot { it.id == draggedId }

        val colSpan = dragged.size.colSpan.coerceAtMost(unitColumns)
        val clampedRow = targetRow.coerceAtLeast(0)
        val clampedCol = targetCol.coerceIn(0, (unitColumns - colSpan).coerceAtLeast(0))

        if (clampedRow == dragged.row && clampedCol == dragged.col) {
            return currentPacked
        }

        val movingForward = clampedRow > dragged.row ||
            (clampedRow == dragged.row && clampedCol > dragged.col)

        val insertIndex = if (movingForward) {
            val lastAtOrBefore = others.indexOfLast { other ->
                other.row < clampedRow || (other.row == clampedRow && other.col <= clampedCol)
            }
            if (lastAtOrBefore == -1) 0 else lastAtOrBefore + 1
        } else {
            val firstAtOrAfter = others.indexOfFirst { other ->
                other.row > clampedRow || (other.row == clampedRow && other.col >= clampedCol)
            }
            if (firstAtOrAfter == -1) others.size else firstAtOrAfter
        }

        val reordered = others.toMutableList().apply {
            add(insertIndex.coerceIn(0, others.size), dragged)
        }.mapIndexed { idx, tile -> tile.copy(sortOrder = idx) }

        return pack(reordered, unitColumns)
    }

    /**
     * Resizes tile [tileId] to [newSize] (enforcing folder and column constraints) and reflows tightly.
     */
    fun resizeAndReflow(
        items: List<TileItem>,
        tileId: String,
        newSize: TileSize,
        unitColumns: Int
    ): List<TileItem> {
        val updated = items.map { item ->
            if (item.id == tileId) {
                val allowed = when {
                    item.isFolder -> TileSize.allowedForFolder()
                    item.tileType == TileType.WIDGET -> TileSize.allowedForWidget()
                    else -> TileSize.allowedForTile(unitColumns)
                }
                val safeSize = if (newSize in allowed) newSize else allowed.first()
                item.copy(size = safeSize)
            } else {
                item
            }
        }
        return pack(updated, unitColumns)
    }

    /**
     * Groups [draggedId] onto [targetId] to create a Windows 10 Mobile folder (or appends to an
     * existing folder if [targetId] is already a folder), then reflows the Start grid.
     */
    fun dropIntoFolder(
        items: List<TileItem>,
        draggedId: String,
        targetId: String,
        unitColumns: Int,
        defaultFolderTitle: String = "Folder",
        newFolderId: String = "folder_${UUID.randomUUID()}"
    ): List<TileItem> {
        if (draggedId == targetId) return pack(items, unitColumns)
        val dragged = items.find { it.id == draggedId } ?: return pack(items, unitColumns)
        val target = items.find { it.id == targetId } ?: return pack(items, unitColumns)

        // Folders cannot be nested inside another folder, and widgets stay top-level on Start
        if (dragged.isFolder || dragged.tileType == TileType.WIDGET || target.tileType == TileType.WIDGET) {
            return pack(items, unitColumns)
        }

        val updated = if (target.isFolder) {
            val childCopy = dragged.copy(
                folderId = target.id,
                size = if (dragged.size == TileSize.LARGE) TileSize.MEDIUM else dragged.size,
                sortOrder = target.folderChildren.size
            )
            items
                .filterNot { it.id == draggedId }
                .map { item ->
                    if (item.id == targetId) {
                        item.copy(folderChildren = item.folderChildren + childCopy)
                    } else {
                        item
                    }
                }
        } else {
            val firstChild = target.copy(
                folderId = newFolderId,
                size = TileSize.MEDIUM,
                sortOrder = 0
            )
            val secondChild = dragged.copy(
                folderId = newFolderId,
                size = TileSize.MEDIUM,
                sortOrder = 1
            )
            val folderTile = TileItem(
                id = newFolderId,
                packageName = "",
                className = "",
                label = defaultFolderTitle,
                size = TileSize.MEDIUM,
                row = target.row,
                col = target.col,
                tileType = TileType.FOLDER,
                customColorHex = target.customColorHex,
                sortOrder = target.sortOrder,
                folderChildren = listOf(firstChild, secondChild)
            )
            items
                .filterNot { it.id == draggedId }
                .map { item -> if (item.id == targetId) folderTile else item }
        }

        return pack(updated, unitColumns)
    }

    /**
     * Removes [childTileId] from [folderId], promoting it back to the top-level Start grid.
     * If 1 or 0 children remain in the folder, the folder automatically dissolves (Windows 10 Mobile behavior).
     */
    fun removeChildFromFolder(
        items: List<TileItem>,
        folderId: String,
        childTileId: String,
        unitColumns: Int
    ): List<TileItem> {
        val folder = items.find { it.id == folderId && it.isFolder } ?: return pack(items, unitColumns)
        val extracted = folder.folderChildren.find { it.id == childTileId } ?: return pack(items, unitColumns)
        val remaining = folder.folderChildren.filterNot { it.id == childTileId }

        val promoted = extracted.copy(folderId = null, sortOrder = folder.sortOrder + 1)

        val updated = mutableListOf<TileItem>()
        for (item in items) {
            if (item.id != folderId) {
                updated.add(item)
            } else {
                when (remaining.size) {
                    0 -> {
                        // Folder dissolved completely; keep promoted tile in its slot
                        updated.add(promoted.copy(sortOrder = folder.sortOrder))
                    }
                    1 -> {
                        // Dissolve folder when only one tile remains
                        val lastSurvivor = remaining.first().copy(
                            folderId = null,
                            sortOrder = folder.sortOrder
                        )
                        updated.add(lastSurvivor)
                        updated.add(promoted)
                    }
                    else -> {
                        updated.add(
                            folder.copy(
                                folderChildren = remaining.mapIndexed { idx, c -> c.copy(sortOrder = idx) }
                            )
                        )
                        updated.add(promoted)
                    }
                }
            }
        }
        return pack(updated.mapIndexed { idx, tile -> tile.copy(sortOrder = idx) }, unitColumns)
    }

    /**
     * Dissolves [folderId], promoting all of its children back to the top-level Start grid in place
     * of the folder, then tightly reflows the grid.
     */
    fun ungroupFolder(
        items: List<TileItem>,
        folderId: String,
        unitColumns: Int
    ): List<TileItem> {
        val folder = items.find { it.id == folderId && it.isFolder } ?: return pack(items, unitColumns)
        val promotedChildren = folder.folderChildren
            .sortedBy { it.sortOrder }
            .map { child -> child.copy(folderId = null) }

        val updated = mutableListOf<TileItem>()
        for (item in items) {
            if (item.id == folderId) {
                updated.addAll(promotedChildren)
            } else {
                updated.add(item)
            }
        }
        return pack(updated.mapIndexed { idx, tile -> tile.copy(sortOrder = idx) }, unitColumns)
    }

    /**
     * Reorders [childTileId] to [targetIndex] inside [folderId], normalizing child `sortOrder`
     * so both the expanded folder grid and the Start tile preview immediately reflect the new order.
     */
    fun reorderFolderChild(
        items: List<TileItem>,
        folderId: String,
        childTileId: String,
        targetIndex: Int,
        unitColumns: Int
    ): List<TileItem> {
        val updated = items.map { item ->
            if (item.id == folderId && item.isFolder) {
                val mutableChildren = item.folderChildren.sortedBy { it.sortOrder }.toMutableList()
                val currentIndex = mutableChildren.indexOfFirst { it.id == childTileId }
                if (currentIndex == -1 || mutableChildren.size < 2) {
                    item
                } else {
                    val clampedTarget = targetIndex.coerceIn(0, mutableChildren.lastIndex)
                    if (currentIndex == clampedTarget) {
                        item
                    } else {
                        val moved = mutableChildren.removeAt(currentIndex)
                        mutableChildren.add(clampedTarget, moved)
                        item.copy(
                            folderChildren = mutableChildren.mapIndexed { idx, child ->
                                child.copy(folderId = folderId, sortOrder = idx)
                            }
                        )
                    }
                }
            } else {
                item
            }
        }
        return pack(updated, unitColumns)
    }

    /**
     * Returns the total number of base unit rows occupied by [items].
     */
    fun totalRows(items: List<TileItem>): Int {
        return items.maxOfOrNull { it.row + it.size.rowSpan } ?: 0
    }

    private fun findFirstFit(
        occupancy: MutableList<BooleanArray>,
        unitColumns: Int,
        colSpan: Int,
        rowSpan: Int
    ): Pair<Int, Int> {
        var row = 0
        while (true) {
            ensureRows(occupancy, row + rowSpan, unitColumns)
            for (col in 0..(unitColumns - colSpan)) {
                if (canFit(occupancy, row, col, colSpan, rowSpan)) {
                    return row to col
                }
            }
            row++
        }
    }

    private fun ensureRows(occupancy: MutableList<BooleanArray>, neededRows: Int, unitColumns: Int) {
        while (occupancy.size < neededRows) {
            occupancy.add(BooleanArray(unitColumns))
        }
    }

    private fun canFit(
        occupancy: List<BooleanArray>,
        startRow: Int,
        startCol: Int,
        colSpan: Int,
        rowSpan: Int
    ): Boolean {
        for (r in startRow until startRow + rowSpan) {
            val rowArr = occupancy[r]
            for (c in startCol until startCol + colSpan) {
                if (rowArr[c]) return false
            }
        }
        return true
    }

    private fun markOccupied(
        occupancy: MutableList<BooleanArray>,
        startRow: Int,
        startCol: Int,
        colSpan: Int,
        rowSpan: Int
    ) {
        for (r in startRow until startRow + rowSpan) {
            val rowArr = occupancy[r]
            for (c in startCol until startCol + colSpan) {
                rowArr[c] = true
            }
        }
    }
}
