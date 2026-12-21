package com.ironvellum.app.domain

import com.ironvellum.app.data.Seed

/** The seeded catalogue rows by name, the way the app hands a set's row to the strength score. */
internal object CatalogueFixture {
    private val byName: Map<String, Exercise> by lazy {
        Seed.exercises.associate { row ->
            row.name.trim().lowercase() to Exercise(
                id = row.id,
                name = row.name,
                muscleGroup = runCatching { MuscleGroup.valueOf(row.muscleGroup) }.getOrDefault(MuscleGroup.CORE),
                isWeighted = row.isWeighted,
                metric = runCatching { ExerciseMetric.valueOf(row.metric) }.getOrDefault(ExerciseMetric.REPS),
                category = row.category,
            )
        }
    }

    /** The catalogue row called [name]; a name the catalogue lacks reads as a loaded custom movement. */
    fun exercise(name: String, metric: ExerciseMetric? = null): Exercise {
        val row = byName[name.trim().lowercase()] ?: Exercise(name = name.trim(), muscleGroup = MuscleGroup.CORE, isWeighted = true)
        return if (metric == null) row else row.copy(metric = metric)
    }

    /** [SetRecords]' `exerciseOf` over the catalogue. */
    val ofSet: (SessionSet) -> Exercise? = { exercise(it.exerciseName) }
}
