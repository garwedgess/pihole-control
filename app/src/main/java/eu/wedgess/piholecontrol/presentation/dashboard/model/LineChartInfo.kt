package eu.wedgess.piholecontrol.presentation.dashboard.model

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ClientOverTimeEntity
import eu.wedgess.piholecontrol.domain.model.OverTimeEntity
import eu.wedgess.piholecontrol.presentation.theme.domainsOnAdListBackground
import eu.wedgess.piholecontrol.presentation.theme.isDark
import eu.wedgess.piholecontrol.presentation.theme.totalQueriesBackground
import eu.wedgess.piholecontrol.utils.ColorGenerator
import eu.wedgess.piholecontrol.utils.UiText

/** @property samples in the order of time. */
sealed class LineChartInfo(
    val title: UiText,
    val legendSubTitle: UiText,
    val samples: List<OverTimeEntity>
) {

    @Composable
    open fun color(): Color = Color.Unspecified

    data class PermittedQueriesOverLineChart(
        val entity: List<OverTimeEntity>
    ) : LineChartInfo(
        title = UiText.StringResource(R.string.home_title_queries_over_time_permitted),
        legendSubTitle = UiText.StringResourceWithArgs(
            R.string.home_legend_sub_title_queries_over_time,
            entity.sumOf { it.hits }
        ),
        samples = entity
    ) {
        @Composable
        override fun color(): Color = MaterialTheme.colorScheme.totalQueriesBackground
    }

    data class BlockedQueriesOverLineChart(
        val entity: List<OverTimeEntity>
    ) : LineChartInfo(
        title = UiText.StringResource(R.string.home_title_queries_over_time_blocked),
        legendSubTitle = UiText.StringResourceWithArgs(
            R.string.home_legend_sub_title_queries_over_time,
            entity.sumOf { it.hits }
        ),
        samples = entity
    ) {
        @Composable
        override fun color(): Color = MaterialTheme.colorScheme.domainsOnAdListBackground
    }

    data class ClientsOverLineChart(
        val entity: ClientOverTimeEntity
    ) : LineChartInfo(
        title = UiText.DynamicString(
            entity.clientName.takeIf { it.isNotBlank() } ?: entity.clientIp
        ),
        legendSubTitle = UiText.StringResourceWithArgs(
            R.string.home_legend_sub_title_queries_over_time,
            entity.clientActivity.sumOf { it.hits }
        ),
        samples = entity.clientActivity
    ) {
        @Composable
        override fun color(): Color =
            ColorGenerator(!MaterialTheme.colorScheme.isDark)
                .generateColor(entity.clientName + entity.clientIp)
    }
}
