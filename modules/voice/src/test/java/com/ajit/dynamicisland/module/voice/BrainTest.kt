package com.ajit.dynamicisland.module.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class BrainTest {
    @Test fun nanoAnswerIsUsed() = assertEquals(NanoStep.ANSWERED, nanoStep("The budget is forty lakh.", tryElsewhere = true))

    /** A cancelled Nano request has tryElsewhere = false; it must stop, not fall through to the AI Engine. */
    @Test fun cancelledNanoRequestDoesNotFallBack() = assertEquals(NanoStep.CANCELLED, nanoStep(null, tryElsewhere = false))

    @Test fun nanoFailureFallsBackToTheAiEngine() = assertEquals(NanoStep.ELSEWHERE, nanoStep(null, tryElsewhere = true))
}
