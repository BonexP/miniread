package com.i.miniread.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.i.miniread.R
import com.i.miniread.viewmodel.MinifluxViewModel

@Composable
fun TodayEntryListScreen(
    viewModel: MinifluxViewModel,
    navController: NavController
) {
    // 复用现有的 EntryListScreen 逻辑

    val todayEntries by viewModel.entries.observeAsState(emptyList())

    // 在进入此屏幕时仅加载当天条目
    LaunchedEffect(Unit) {
        viewModel.fetchTodayEntries()
    }

    if (todayEntries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.today_entry_list_empty),
                style = MaterialTheme.typography.titleLarge,
                color = Color.Gray
            )
        }
    } else {
        LazyColumn(modifier = Modifier.padding(16.dp)) {
            itemsIndexed(todayEntries) { index, entry ->
                EntryItem(
                    viewModel, entry,
                    onClick = {
                        navController.navigate("articleDetail?entryId=${entry.id}")
                    },

                    )
                // 与 EntryListScreen 一致：满页倍数才在末项触底加载，避免首屏/同一 offset 重复触发。
                if (index == todayEntries.lastIndex && todayEntries.size % MinifluxViewModel.PAGE_SIZE == 0) {
                    LaunchedEffect(todayEntries.size) {
                        viewModel.loadMoreEntries()
                    }
                }
            }
        }
    }
}
