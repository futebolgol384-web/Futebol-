package com.example

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.career.CareerEngine
import com.example.data.WorldDatabaseGenerator
import com.example.model.TacticalBuildUp
import com.example.model.TacticalPressStyle
import com.example.model.TeamTactics
import com.example.persistence.VnxAppDatabase
import com.example.persistence.VnxRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("VNX Soccer", appName)
  }

  @Test
  fun `main activity enforces sensorLandscape orientation in manifest`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val info = context.packageManager.getActivityInfo(
      android.content.ComponentName(context, MainActivity::class.java),
      0
    )
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, info.screenOrientation)
  }

  @Test
  fun `offline Room and Moshi repository persists clubs tactics and careers`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, VnxAppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = VnxRepository(db.gameSaveDao())
      val clubs = WorldDatabaseGenerator.generateWorldClubs().mapIndexed { idx, club ->
        if (idx == 0) {
          club.copy(
            tactics = TeamTactics(
              pressStyle = TacticalPressStyle.HIGH_PRESS,
              buildUp = TacticalBuildUp.FAST_COUNTER,
              offensiveWidth = 1.15f,
              defensiveDepth = 1.10f
            )
          )
        } else club
      }
      val leagueClubs = clubs.filter { it.leagueId == clubs[0].leagueId }
      val pool = WorldDatabaseGenerator.generateTransferMarketPool()
      val manager = CareerEngine.createManagerCareer("Téc. Teste", clubs[0], leagueClubs, pool)

      repo.saveAll(
        clubs = clubs,
        playerCareer = null,
        managerCareer = manager,
        controlSettings = com.example.model.ControlSettings(),
        matchSettings = com.example.model.MatchSettings()
      )

      val saved = repo.loadOnce()
      assertNotNull(saved)
      val decodedClubs = repo.decodeClubs(saved?.clubsJson)
      val decodedManager = repo.decodeManagerCareer(saved?.managerCareerJson)
      assertNotNull(decodedClubs)
      assertNotNull(decodedManager)
      assertEquals(TacticalPressStyle.HIGH_PRESS, decodedClubs!![0].tactics.pressStyle)
      assertEquals(TacticalBuildUp.FAST_COUNTER, decodedClubs[0].tactics.buildUp)
      assertEquals("Téc. Teste", decodedManager!!.managerName)
    } finally {
      db.close()
    }
  }

  @Test
  fun `extracted stickman 2014 audio fields and ui assets are bundled in apk`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val audioFiles = context.assets.list("stickman2014/audio")?.toSet() ?: emptySet()
    val fieldFiles = context.assets.list("stickman2014/fields")?.toSet() ?: emptySet()
    val uiFiles = context.assets.list("stickman2014/ui")?.toSet() ?: emptySet()

    assertEquals(16, audioFiles.size)
    assertTrue(audioFiles.contains("Kick.ogg"))
    assertTrue(audioFiles.contains("CrowdGoal.ogg"))
    assertTrue(audioFiles.contains("soundtrack.ogg"))

    assertEquals(14, fieldFiles.size)
    assertTrue(fieldFiles.contains("Field1L-hd.jpg"))
    assertTrue(fieldFiles.contains("FieldBeachL-hd.jpg"))
    assertTrue(fieldFiles.contains("FieldStreetR-hd.jpg"))

    assertTrue(uiFiles.contains("MenuStart-hd.jpg"))
    assertTrue(uiFiles.contains("HudButtonPause-hd.png"))
  }
}
