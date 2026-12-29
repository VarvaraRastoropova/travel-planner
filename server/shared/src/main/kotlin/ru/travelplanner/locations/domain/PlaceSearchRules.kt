package ru.travelplanner.locations.domain

object PlaceSearchRules {
    fun nearbyRadiusLimit(tags: Map<String, String>): Int = if (tags["aeroway"] == "aerodrome") 50_000 else 10_000

    fun validate(tags: Map<String, String>, name: String?) {
        require(tags.size in 1..5) { "Error: Specify between 1 and 5 place tags." }
        require(tags["cuisine"]?.matches(Regex("[a-z][a-z0-9_]{0,59}")) != false) { "Error: Invalid cuisine tag." }
        require(
            tags.all { (key, value) ->
                key.matches(Regex("[a-zA-Z0-9_:]{1,60}")) && value.isNotBlank() && value.length <= 100 && value.none { it.isISOControl() }
            },
        ) { "Error: Invalid place tags." }
        require(
            name == null ||
                name.isNotBlank() &&
                name.length <= 200 &&
                name.none {
                    it.isISOControl()
                },
        ) { "Error: Invalid place name filter." }
    }
}
