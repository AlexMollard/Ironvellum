package com.ironvellum.app.domain

/**
 * The Stats lift finder: which movements a typed query names, the ones the lifter has logged ahead of the rest of the
 * catalogue. Gear never filters it: a lift the lifter owns no kit for still has a history page.
 */
object LiftSearch {
    class Result(val logged: List<Exercise>, val rest: List<Exercise>) {
        val isEmpty get() = logged.isEmpty() && rest.isEmpty()
    }

    /** Every word of [query] must appear in the name; names starting with the first word lead, then the shorter name. */
    fun find(query: String, catalogue: Collection<Exercise>, loggedIds: Set<Long>, limit: Int = 8): Result {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return Result(emptyList(), emptyList())
        val hits = catalogue
            .filter { exercise -> exercise.name.lowercase().let { name -> words.all { it in name } } }
            .sortedWith(
                compareByDescending<Exercise> { it.name.lowercase().startsWith(words.first()) }
                    .thenBy { it.name.length }
                    .thenBy { it.name },
            )
        val (logged, rest) = hits.partition { it.id in loggedIds }
        return Result(logged.take(limit), rest.take(limit))
    }
}
