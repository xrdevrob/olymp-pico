package com.ambientintent.olymp.ui.place

import com.ambientintent.olymp.ui.stage.StageSession

/** Whether the place Stage is open (see [StageSession]), and its debug launch script options. */
object PlaceStageSession : StageSession() {
    /** Debug launch scripts (`place-panorama`): open splat scenes on their panorama alternative. */
    @Volatile
    var debugPreferPanorama = false

    /** Debug launch scripts (`place-look`): look slowly around each scene once it is in, for demo recording. */
    @Volatile
    var debugLookAround = false

    /**
     * Debug launch scripts (`place-eyes <metres> [degrees]`): the head pose each scene stands at,
     * instead of the tracked one, to check placement for other heights and headings.
     */
    @Volatile
    var debugEyes: Pair<Float, Float>? = null
}
