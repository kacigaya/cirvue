package app.cirvue.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import app.cirvue.BuildConfig
import app.cirvue.R
import app.cirvue.search.openLink
import app.kit.ui.AboutDeveloperRow
import app.kit.ui.AboutLinkRow
import app.kit.ui.AboutScreen
import app.kit.ui.LicenseTextScreen
import app.kit.ui.LicensesScreen
import app.kit.ui.SettingsGroup
import java.io.Serializable

private const val DEVELOPER_URL = "https://github.com/kacigaya"
private const val SOURCE_URL = "https://github.com/kacigaya/cirvue"

/** The About pages above Home. Serializable, so the open page survives recreation. */
sealed interface AboutPage : Serializable {
    data object About : AboutPage
    data object Licenses : AboutPage

    /** The text of the license named [license]; [entry] is null for Cirvue's own license. */
    data class Text(val license: String, val entry: String?) : AboutPage
}

/** The page that system back returns to; null is Home. */
val AboutPage.parent: AboutPage?
    get() = when (this) {
        AboutPage.About -> null
        AboutPage.Licenses -> AboutPage.About
        is AboutPage.Text -> if (entry == null) AboutPage.About else AboutPage.Licenses
    }

@Composable
fun AboutPages(page: AboutPage, onPage: (AboutPage?) -> Unit) {
    val context = LocalContext.current
    val back = painterResource(R.drawable.ic_arrow_back)
    val backLabel = stringResource(R.string.action_back)
    val open = painterResource(R.drawable.ic_open_in_new)
    val chevron = painterResource(R.drawable.ic_chevron_right)
    val onBack = { onPage(page.parent) }
    val components = OpenSourceLicenses.sumOf { it.entries.size }
    when (page) {
        AboutPage.About -> AboutScreen(
            title = stringResource(R.string.about_title),
            appName = stringResource(R.string.app_name),
            version = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            backIcon = back,
            backLabel = backLabel,
            onBack = onBack,
        ) {
            item(key = "developer") {
                SettingsGroup(title = stringResource(R.string.about_developer)) {
                    AboutDeveloperRow(
                        name = stringResource(R.string.about_developer_name),
                        summary = stringResource(R.string.about_developer_link),
                        avatar = painterResource(R.drawable.developer_avatar),
                        openIcon = open,
                        onClick = { openLink(context, DEVELOPER_URL.toUri()) },
                    )
                }
            }
            item(key = "credits") {
                SettingsGroup(title = stringResource(R.string.about_credits)) {
                    AboutLinkRow(
                        title = stringResource(R.string.about_source),
                        summary = stringResource(R.string.about_source_link),
                        openIcon = open,
                        onClick = { openLink(context, SOURCE_URL.toUri()) },
                        icon = painterResource(R.drawable.ic_code),
                        index = 0,
                        count = 3,
                    )
                    val appLicense = stringResource(R.string.about_app_license_name)
                    AboutLinkRow(
                        title = stringResource(R.string.about_app_license),
                        summary = appLicense,
                        openIcon = chevron,
                        onClick = { onPage(AboutPage.Text(appLicense, null)) },
                        icon = painterResource(R.drawable.ic_license),
                        index = 1,
                        count = 3,
                    )
                    AboutLinkRow(
                        title = stringResource(R.string.about_licenses),
                        summary = pluralStringResource(
                            R.plurals.about_licenses_summary,
                            components,
                            components,
                            OpenSourceLicenses.joinToString { it.short },
                        ),
                        openIcon = chevron,
                        onClick = { onPage(AboutPage.Licenses) },
                        icon = painterResource(R.drawable.ic_document),
                        index = 2,
                        count = 3,
                    )
                }
            }
        }
        AboutPage.Licenses -> LicensesScreen(
            title = stringResource(R.string.about_licenses),
            groups = OpenSourceLicenses.map { it.group },
            onOpen = { group, entry -> onPage(AboutPage.Text(group.license, entry.name)) },
            openIcon = chevron,
            backIcon = back,
            backLabel = backLabel,
            onBack = onBack,
            subtitle = pluralStringResource(R.plurals.licenses_subtitle, components, components),
        )
        is AboutPage.Text -> {
            val text = if (page.entry == null) R.raw.license_cirvue else OpenSourceLicenses.first { it.name == page.license }.text
            val resources = LocalResources.current
            val paragraphs = remember(text, resources) {
                licenseParagraphs(resources.openRawResource(text).bufferedReader().use { it.readText() })
            }
            LicenseTextScreen(
                title = page.entry ?: stringResource(R.string.about_app_license),
                paragraphs = paragraphs,
                backIcon = back,
                backLabel = backLabel,
                onBack = onBack,
                subtitle = page.license,
            )
        }
    }
}
