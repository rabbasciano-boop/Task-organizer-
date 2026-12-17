package com.example.taskorganizer

import java.text.Normalizer
import java.util.Locale

private val accents = Regex("\\p{M}+")
private val separators = Regex("[^\\p{L}\\p{N}]+")
private val measures = Regex("\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|g|gr|ml|l|cl|pz|oz|lb)\\b")

internal fun productKey(title: String): String {
    val lower = Normalizer.normalize(title.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(accents, "").replace(measures, " ")
    return lower.replace(separators, " ").trim()
}

// Whole words and specific phrases take precedence over ambiguous ingredients.
private fun rule(section: String, words: String) = section to Regex("(?:^| )(?:$words)(?: |$)")
private val groceries = listOf(
    rule("home", "sapone (per )?(i |il |da )?(piatti|bucato)|dish soap|carta (forno|cucina|assorbente)|crema abrasiva|ammorbidente|detersiv[oi]|detergente (pavimenti|vetri)|candeggina|spugn[ae]|sgrassatore|sacchetti|detergent|bleach|laundry|cleaner|sponge|paper towels"),
    rule("care", "shampoo|shampoo secco|balsamo|bagnoschiuma|bagnodoccia|docciaschiuma|gel doccia|sapone|saponetta|dentifrici[oi]|spazzolin[io]|filo interdentale|collutorio|deodorant[ei]?|shaving foam|assorbente|crema idratante|colluttorio|dischetti struccanti|rasoi[oi]|lamette|schiuma da barba|assorbenti|tamponi|pannolin[io]|salviette|fazzoletti|carta igienica|cotone idrofilo|cotton fioc|detergente (intimo|viso)|crem[ae] (per (il |le |la )?)?(viso|corpo|mani|solare|idratante|da barba)|latte (detergente|solare|corpo)|struccante|profumo|mascara|trucco|ceretta|conditioner|body wash|shower gel|toothpaste|toothbrush(es)?|mouthwash|floss|soap|razors?|shaving cream|sunscreen|toilet paper|diapers|wipes|lotion|moisturizer"),
    rule("frozen", "surgelat[aeio]|congelat[aeio]|gelat[io]|ghiacciol[io]|frozen|ice cream"),
    rule("drinks", "latte (di|d|vegetale)|acqua|succo|succhi|bibit[ae]|spremut[ae]|water|juice|soda|(almond|oat|soy|rice) milk"),
    rule("pantry", "pasta|riso|cereali|farina|zucchero|olio|sale|pepe|aceto|pesto|tonno in scatola|caffe|cioccolat[oa]|crema di|pelati|passata|sugo|fagioli|ceci|lenticchie|miele|marmellata|burro di arachidi|peanut butter|rice|flour|sugar|oil|salt|coffee|cereal|chocolate|tomato sauce|canned tuna"),
    rule("bakery", "pane|panin[io]|focacc[ei]a?|baguette|cornett[oi]|rosett[ae]|grissini|biscott[io]|brioche|croissant|bread|buns?|cookies|biscuits"),
    rule("dairy", "gorgonzola|zola|latte|yogurt|yoghurt|skyr|uova|uovo|panna|burro|formagg(io|i)|mozzarell[ae]|ricotta|mascarpone|burrata|pecorino|parmigiano|grana|stracchino|brie|scamorza|feta|provola|provolone|crescenza|taleggio|fontina|emmental|gouda|robiola|asiago|cheddar|kefir|camembert|philadelphia|milk|eggs?|cheese|butter|cream"),
    rule("produce", "per[ae]|mel[ae]|banan[ae]|aranc(ia|e)|pomodor[oi]|pomodorin[oi]|uva|insalata|patat[ea]|zucchin[aei]|spinaci|carot[ae]|aglio|cipoll[ea]|sedano|limon[ei]|frutta|verdura|fragol[ea]|peperon[ei]|melanzan[ae]|broccol[io]|finocchi[oi]?|avocado|kiwi|apples?|pears?|bananas?|vegetables?|potato(es)?|tomato(es)?|fruit|salad|carrots?|oranges?|onions?|lettuce"),
    rule("meat", "pollo|merluzzo|carne|manzo|bistecc(a|he)|pesce|salmone|tonno|tacchino|prosciutto|salame|salsicc(ia|e)|chicken|beef|fish|salmon|meat|ham|tuna|turkey"),
    rule("health", "vitamin[ae]?|cerott[io]|farmac[oi]|integrator[ei]|medicin[ae]|garze|termometro|vitamins|bandages|medicine")
)
private val travel = listOf(
    rule("documents", "passaport[oi]|carta (d |di )?identita|document[oi]|tessera|patente|visto|passport|id card|visa|license"),
    rule("bookings", "bigliett[oi]|prenotazion[ei]|treno|hotel|volo|check in|tickets?|flight|train|bookings?|boarding pass"),
    rule("suitcase", "scarpe|giacca|vestiti|magli[ae]|magliett[ae]|maglion[ei]|pigiama|pantaloni|calz[ei]|costume|shampoo|shoes|clothes|socks|shirts?|jeans|jacket"),
    rule("accessories", "adattator[ei]|caricator[ei]|caricabatterie|cav[oi]|cuffie|occhiali|zaino|power bank|charger|adapter|cable|headphones|backpack")
)
internal fun detectShoppingAisle(title: String, fallback: String = "other"): String {
    val key = productKey(title)
    return groceries.firstOrNull { it.second.containsMatchIn(key) }?.first ?: fallback
}
internal fun detectTravelSection(key: String) = travel.firstOrNull { it.second.containsMatchIn(key) }?.first ?: "other"
