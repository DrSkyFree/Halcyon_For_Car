package com.ella.music.ui.analytics

internal fun recentPlaybackTypeVisible(
    row: RecentPlaybackRow,
    tab: RecentPlaybackTab,
    folderTypes: Set<String>
): Boolean = when (tab) {
    RecentPlaybackTab.Folder -> (if (row.nestedFolder) "nested_folder" else "folder") in folderTypes
    else -> true
}
