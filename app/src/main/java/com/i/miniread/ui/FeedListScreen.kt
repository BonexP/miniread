package com.i.miniread.ui

import android.util.Log
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.materialIcon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.i.miniread.R
import com.i.miniread.network.Feed
import com.i.miniread.viewmodel.MinifluxViewModel
import kotlinx.coroutines.launch

@Composable
fun FeedListScreen(
    viewModel: MinifluxViewModel,
    onFeedSelected: (Int) -> Unit,
) {
    val feeds by viewModel.feeds.observeAsState(emptyList())
    // 可空：null 表示未读计数尚未加载或加载失败（失败时 ViewModel 保留上次值/不发布）
    val feedUnreadCounts by viewModel.feedUnreadCounts.observeAsState()
    var isEditMode by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 在FeedListScreen顶部添加，用于获取未读计数
    LaunchedEffect(Unit) {
        viewModel.fetchFeedsUnreadCount()
        viewModel.fetchFeeds()
    }

    // 使用 remember 保存可变的排序列表（所有订阅源，用于编辑模式）
    val sortedFeeds = remember { mutableStateListOf<Feed>() }

    // 仅当 feeds 变化时加载自定义排序；计数刷新不能重置正在编辑的未保存排序
    LaunchedEffect(feeds) {
        sortedFeeds.clear()
        if (feeds.isNotEmpty()) {
            sortedFeeds.addAll(viewModel.loadCustomFeedOrder(feeds.filter { !it.disabled }))
        }
    }

    // 根据模式过滤订阅源：编辑模式或计数为 null（未加载/失败）显示全部，正常模式只显示有未读的
    val displayedFeeds = remember(sortedFeeds.toList(), feedUnreadCounts, isEditMode) {
        val counts = feedUnreadCounts
        if (isEditMode || counts == null) {
            sortedFeeds.toList()
        } else {
            // 正常模式：只显示有未读条目的订阅源
            sortedFeeds.filter { feed ->
                val unreadCount = counts[feed.id] ?: 0
                unreadCount > 0
            }
        }
    }

    Log.d("FeedListScreen", "Number of feeds: ${feeds.size}")
    Log.d("FeedListScreen", "Number of Enabled feeds: ${sortedFeeds.size}")
    Log.d("FeedListScreen", "Number of Displayed feeds (with unread): ${displayedFeeds.size}")
    Log.d("FeedListScreen", "Edit mode: $isEditMode")

    Box(modifier = Modifier.fillMaxSize()) {
        if (displayedFeeds.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isEditMode) stringResource(R.string.feed_list_empty_no_feeds) else stringResource(R.string.feed_list_empty_all_read),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.Gray
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 88.dp
                )
            ) {
                if (isEditMode) {
                    // 编辑模式：使用 itemsIndexed 并且直接操作 sortedFeeds
                    itemsIndexed(
                        items = sortedFeeds.toList(),
                        key = { _, feed -> feed.id }
                    ) { index, feed ->
                        FeedItem(
                            feed = feed,
                            unreadCount = feedUnreadCounts.orEmpty()[feed.id] ?: 0,
                            isEditMode = isEditMode,
                            onMoveUp = if (index > 0) {
                                {
                                    val temp = sortedFeeds[index]
                                    sortedFeeds[index] = sortedFeeds[index - 1]
                                    sortedFeeds[index - 1] = temp
                                }
                            } else null,
                            onMoveDown = if (index < sortedFeeds.size - 1) {
                                {
                                    val temp = sortedFeeds[index]
                                    sortedFeeds[index] = sortedFeeds[index + 1]
                                    sortedFeeds[index + 1] = temp
                                }
                            } else null,
                            onClick = {
                                if (!isEditMode) {
                                    Log.d("FeedListScreen", "Feed Using: $feed")
                                    onFeedSelected(feed.id)
                                }
                            },
                            onMarkAsRead = {
                                viewModel.markFeedAsRead(feed.id)
                                Log.d("FeedList", "FeedListScreen: invoke onMarkAsRead in FeedlistScreen!")
                            }
                        )
                    }
                } else {
                    // 正常模式：只显示有未读的订阅源
                    items(
                        items = displayedFeeds,
                        key = { feed -> feed.id }
                    ) { feed ->
                        FeedItem(
                            feed = feed,
                            unreadCount = feedUnreadCounts.orEmpty()[feed.id] ?: 0,
                            isEditMode = isEditMode,
                            onClick = {
                                Log.d("FeedListScreen", "Feed Using: $feed")
                                onFeedSelected(feed.id)
                            },
                            onMarkAsRead = {
                                viewModel.markFeedAsRead(feed.id)
                                Log.d("FeedList", "FeedListScreen: invoke onMarkAsRead in FeedlistScreen!")
                            }
                        )
                    }
                }
            }
        }

        // 浮动操作按钮 - 切换编辑模式
        FloatingActionButton(
            onClick = {
                if (isEditMode) {
                    // 退出编辑模式时保存排序
                    scope.launch {
                        viewModel.saveFeedOrder(sortedFeeds)
                    }
                }
                isEditMode = !isEditMode
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = if (isEditMode) Icons.Default.Done else Icons.Default.Edit,
                contentDescription = if (isEditMode) stringResource(R.string.feed_list_action_save_order) else stringResource(R.string.feed_list_action_edit_order)
            )
        }
    }
}

@Composable
fun FeedItem(
    feed: Feed,
    unreadCount: Int = feed.unreadCount,
    isEditMode: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onClick: () -> Unit,
    onMarkAsRead: () -> Unit
) {
    val title = feed.title
    var showConfirmDialog by remember { mutableStateOf(false) }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(stringResource(R.string.feed_list_dialog_mark_read_title)) },
            text = { Text(stringResource(R.string.feed_list_dialog_mark_read_message, feed.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        onMarkAsRead()
                    }
                ) {
                    Text(stringResource(R.string.feed_list_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false }
                ) {
                    Text(stringResource(R.string.feed_list_dialog_cancel))
                }
            }
        )
    }

    MiniCard(
        onClick = onClick,
        enabled = !isEditMode
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 编辑模式下显示拖拽手柄
            if (isEditMode) {
                Row {
                    if (onMoveUp != null) {
                        IconButton(onClick = onMoveUp) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.feed_list_move_up)
                            )
                        }
                    }
                    if (onMoveDown != null) {
                        IconButton(onClick = onMoveDown) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.feed_list_move_down)
                            )

                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = miniCardTitleColor(),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (unreadCount > 0) stringResource(R.string.feed_list_entry_unread_count, unreadCount) else stringResource(R.string.feed_list_entry_all_read),
                    style = MaterialTheme.typography.bodyMedium,
                    color = miniCardSecondaryColor(),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 非编辑模式下显示标记已读按钮
            if (!isEditMode) {
                IconButton(onClick = { showConfirmDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Done,
                        contentDescription = stringResource(R.string.feed_list_mark_as_read)
                    )
                }
            }
        }
    }
}
