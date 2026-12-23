package com.autospanish.app.study

import com.autospanish.app.data.WordEntity
import uniffi.spanish_uniffi.FfiReviewRating
import uniffi.spanish_uniffi.FfiSrsState
import uniffi.spanish_uniffi.uniffiApplyReview

enum class ReviewRating(val quality: Int) {
    AGAIN(1),
    HARD(3),
    GOOD(4),
    EASY(5),
}

object SpacedRepetition {

    fun applyReview(
        word: WordEntity,
        rating: ReviewRating,
        nowMs: Long = System.currentTimeMillis(),
    ): WordEntity {
        val state = FfiSrsState(
            timesTried = word.timesTried,
            timesCorrect = word.timesCorrect,
            nextReviewDate = word.nextReviewDate,
            intervalDays = word.intervalDays,
            easeFactor = word.easeFactor,
            repetitions = word.repetitions,
            lapseCount = word.lapseCount,
            lastReviewedDate = word.lastReviewedDate,
        )
        val ffiRating = when (rating) {
            ReviewRating.AGAIN -> FfiReviewRating.AGAIN
            ReviewRating.HARD -> FfiReviewRating.HARD
            ReviewRating.GOOD -> FfiReviewRating.GOOD
            ReviewRating.EASY -> FfiReviewRating.EASY
        }
        val upd = uniffiApplyReview(state, ffiRating, nowMs)
        return word.copy(
            timesTried = upd.timesTried,
            timesCorrect = upd.timesCorrect,
            nextReviewDate = upd.nextReviewDate,
            intervalDays = upd.intervalDays,
            easeFactor = upd.easeFactor,
            repetitions = upd.repetitions,
            lapseCount = upd.lapseCount,
            lastReviewedDate = upd.lastReviewedDate,
        )
    }
}
