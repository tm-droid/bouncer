package com.tanush.bouncer.network

/**
 * Cricbuzz "crests" that are only the side's name set in blue type on a white box: every Indian state
 * side and a few invitational elevens. Drawn at crest size they are a blur beside the same code in a
 * readable face, so they count as no crest. Found by colour in the bundled crests and each one looked
 * at (December 2026). `tools/update_logos.py` drops the same ids, from `tools/text_crest_ids.json`.
 */
internal val TEXT_ONLY_CREST_IDS: Set<String> = setOf(
    "172154", "172175", "172176", "172179", "172184", "172185", "172186", "172187",
    "172230", "172232", "172236", "172238", "172239", "172260", "172285", "172286",
    "172287", "172288", "172289", "172290", "172292", "172293", "172294", "172295",
    "172296", "172297", "172298", "172299", "172300", "172301", "172303", "172304",
    "172305", "172306", "172307", "172338", "172339", "172340", "172345", "172350",
    "172354", "172365", "172374", "172395", "172396", "172397", "172416", "172417",
    "172428", "172505", "172506", "172507", "172508", "172509", "172510", "172513",
    "172514", "172515", "172516", "242496", "244269", "248524", "248603", "248604",
    "248605", "544437", "544438", "776345", "776394", "776395", "776489",
)
