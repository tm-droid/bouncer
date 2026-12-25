package com.tanush.bouncer.ui.screens.matchdetail.v2

import android.text.format.DateFormat
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.PastWeather
import com.tanush.bouncer.data.history.trimmed
import com.tanush.bouncer.models.ForecastSummary
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardText
import com.tanush.bouncer.ui.components.v2.StatRowV2
import com.tanush.bouncer.ui.components.v2.TitledCard
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What it was like on the day, or what is forecast, and the pitch in the preview's own words. */
internal fun LazyListScope.infoConditionsItems(forecast: ForecastSummary?, past: PastWeather?, pitch: String?) {
    if (past != null) item(key = "weather_card") { PastWeatherCard(past) }
    if (forecast != null) item(key = "forecast_card") { ForecastCard(forecast) }
    if (!pitch.isNullOrBlank()) {
        item(key = "pitch_card") {
            TitledCard(stringResource(R.string.match_info_pitch_report)) { CardText(pitch) }
        }
    }
}

/**
 * The forecast for the hours ahead. Labelled as a forecast, with its source and the time it was
 * fetched — it is never the weather at the ground, and a field the source left out is left off.
 */
@Composable
private fun ForecastCard(forecast: ForecastSummary) {
    val context = LocalContext.current
    val fetched = remember(forecast.fetchedAt) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(forecast.fetchedAt))
    }
    val rows = listOfNotNull(
        forecast.maxRainChance?.let { pluralStringResource(R.plurals.match_info_forecast_rain, forecast.hours, forecast.hours) to "$it%" },
        forecast.tempC?.let { stringResource(R.string.match_info_forecast_temperature) to "$it°C" },
        forecast.windKph?.let { stringResource(R.string.match_info_forecast_wind) to "$it km/h" },
        forecast.humidity?.let { stringResource(R.string.match_info_forecast_humidity) to "$it%" },
        forecast.cloud?.let { stringResource(R.string.match_info_forecast_cloud) to "$it%" },
    )
    TitledCard(stringResource(R.string.match_info_forecast)) {
        WeatherRows(rows)
        WeatherSource(stringResource(R.string.match_info_forecast_source, fetched))
    }
}

/** What the weather was on the day, with the credit Open-Meteo's licence asks for. */
@Composable
private fun PastWeatherCard(weather: PastWeather) {
    val rows = listOf(
        stringResource(R.string.info_highest_temperature) to "${weather.maxTempC.trimmed()}°C",
        stringResource(R.string.info_rain) to "${weather.rainMm.trimmed()} mm",
        stringResource(R.string.match_info_forecast_wind) to "${weather.windKph} km/h",
        stringResource(R.string.match_info_forecast_humidity) to "${weather.humidityPercent}%",
        stringResource(R.string.match_info_forecast_cloud) to "${weather.cloudPercent}%",
    )
    TitledCard(stringResource(R.string.match_info_weather)) {
        WeatherRows(rows)
        WeatherSource(stringResource(R.string.match_info_weather_source))
    }
}

@Composable
private fun WeatherRows(rows: List<Pair<String, String>>) {
    rows.forEach { (label, value) -> StatRowV2(label = label, value = value) }
}

@Composable
private fun WeatherSource(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(horizontal = CARD_INSET, vertical = 12.dp),
    )
}
