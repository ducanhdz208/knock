package io.github.ducanhdz208.knock.ui.keeper

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Note
import io.github.ducanhdz208.knock.ui.parts.Page

/**
 * The languages of the app, each named in itself so that its speakers find it.
 * Android keeps the choice, the same one as in the phone's own settings for this app.
 */
enum class AppLanguage(private val tag: String, private val ownName: String?) {
    PHONE("", null), ENGLISH("en", "English"), VIETNAMESE("vi", "Tiếng Việt");

    @Composable
    fun title(): String = ownName ?: stringResource(R.string.language_phone)

    /** Android redraws the app in the new language by itself. */
    fun choose(context: Context) {
        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
    }

    companion object {
        fun chosen(context: Context): AppLanguage {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) return PHONE
            return entries.firstOrNull { it.tag == locales[0].language } ?: PHONE
        }
    }
}

@Composable
fun LanguagePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val chosen = AppLanguage.chosen(context)
    Page(stringResource(R.string.language), onBack) {
        Card(Modifier.padding(top = 12.dp)) {
            AppLanguage.entries.forEachIndexed { index, language ->
                if (index > 0) Divider()
                Line(
                    language.title(), onClick = { language.choose(context) },
                    trailing = { if (language == chosen) Icon(Icons.Check, 20.dp) },
                )
            }
        }
        Note(stringResource(R.string.language_note, context.knock.house.settings.value.keeper.name))
    }
}
