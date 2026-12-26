package eu.wedgess.piholecontrol.presentation.compose

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.utils.UiText

sealed interface ResultType {

    sealed interface Error : ResultType {
        data class WithTitle(val title: UiText) : Error
        data class WithTitleAndSubTitle(
            val title: UiText,
            val subTitle: UiText
        ) : Error
        data class WithTitleAndSubTitleAndRetry(
            val title: UiText,
            val subTitle: UiText,
            val onRetry: () -> Unit
        ) : Error
    }

    sealed interface Empty : ResultType {
        data class WithTitle(val title: UiText) : Empty
        data class WithTitleAndSubTitle(
            val title: UiText,
            val subTitle: UiText
        ) : Empty
    }

    sealed interface Loading : ResultType {
        data class WithTitle(val title: UiText = UiText.StringResource(R.string.all_loading)) : Loading
        data class WithTitleAndSubTitle(val title: UiText, val subtitle: UiText) : Loading
    }
}
