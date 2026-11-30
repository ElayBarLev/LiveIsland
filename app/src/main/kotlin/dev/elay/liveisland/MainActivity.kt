package dev.elay.liveisland

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Hub: one entry per screen. Wave 1 adds the creature lab, gallery, onboarding and calibration here. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setScrollingColumn {
            addView(text("Live Island", 24f))
            addView(text("A little friend that lives by the camera hole. Work in progress.").apply {
                setPadding(0, dp(8), 0, dp(12))
            })
            addView(button("Creature lab") {
                startActivity(Intent(this@MainActivity, CreatureLabActivity::class.java))
            })
            addView(button("Seed gallery") {
                startActivity(Intent(this@MainActivity, SeedGalleryActivity::class.java))
            })
            addView(button("Live Update tester") {
                startActivity(Intent(this@MainActivity, LiveUpdateTesterActivity::class.java))
            })
        }
    }
}
