package droidmony

/** Where Android's Home key leads while Droidmony has the place of Android's home screen. */
enum class Way { START, SHOW, PAGES;
    companion object {
        /**
         * `ready`: the setup is done and there is a container; `alive`: the app's process and HarmonyOS' programs both run; `boot`: which start of the phone this is, `begun` the one in which HarmonyOS was last started from here.
         * It is started once for each start of the phone and no more: one that was switched off, was refused or fell over leads to the pages, not round in a circle.
         */
        fun of(ready: Boolean, alive: Boolean, stage: Stage, boot: Int, begun: Int?): Way = when {
            alive -> if (stage == Stage.OFF || stage == Stage.STOPPING) PAGES else SHOW
            ready && boot != begun -> START
            else -> PAGES
        }
    }
}
