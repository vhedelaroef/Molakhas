package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalAppStrings

/**
 * Google-style paginated search results footer: Prev / page number chips (1, 2, 3...) / Next,
 * plus current page and result range indicator.
 */
@Composable
fun SearchPaginationBar(
    currentPage: Int,
    pageItemCount: Int,
    hasNextPage: Boolean,
    maxVisitedPage: Int,
    pageSize: Int = 10,
    isLoading: Boolean = false,
    onSelectPage: (Int) -> Unit,
    tagPrefix: String = "search_pagination",
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    if (pageItemCount == 0 && currentPage <= 1) return

    val startIdx = (currentPage - 1) * pageSize + 1
    val endIdx = startIdx + pageItemCount - 1
    val knownTotalPages = maxOf(
        currentPage + (if (hasNextPage) 1 else 0),
        maxVisitedPage
    ).coerceAtLeast(1)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.pageIndicator(currentPage),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (pageItemCount > 0) {
                    Text(
                        text = strings.resultsRangeLabel(startIdx, endIdx, if (hasNextPage) endIdx + pageSize else endIdx),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = { if (currentPage > 1) onSelectPage(currentPage - 1) },
                    enabled = currentPage > 1 && !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${tagPrefix}_prev")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                        contentDescription = strings.prevPage,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(strings.prevPage, maxLines = 1)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (p in 1..knownTotalPages) {
                        val isCurrent = p == currentPage
                        FilterChip(
                            selected = isCurrent,
                            enabled = !isLoading,
                            onClick = { if (!isCurrent) onSelectPage(p) },
                            label = {
                                Text(
                                    text = "$p",
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("${tagPrefix}_page_$p")
                        )
                    }
                }

                OutlinedButton(
                    onClick = { if (hasNextPage) onSelectPage(currentPage + 1) },
                    enabled = hasNextPage && !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${tagPrefix}_next")
                ) {
                    Text(strings.nextPage, maxLines = 1)
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                        contentDescription = strings.nextPage,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
