package com.jms.imagePicker.data

/**
 * Remembers the keys already handed out and filters them out of later batches.
 *
 * The grid uses each item's uri as its key and crashes on a duplicate key. Keyset paging
 * already keeps pages apart, but MediaStore can change between two page loads before the
 * PagingSource is invalidated (for example an item whose date moves it to a later page).
 * One instance lives as long as one PagingSource, so a refresh starts with an empty set.
 */
internal class SeenKeys<K> {
    private val seen = HashSet<K>()

    /** Returns the items whose key was not returned before, and remembers their keys. */
    @Synchronized
    fun <T> filterNew(items: List<T>, key: (T) -> K): List<T> = items.filter { seen.add(key(it)) }
}
