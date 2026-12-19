package com.example

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aura.music.navigation.*
import org.junit.Rule
import org.junit.Test

class TabRestorationTest {
  @get:Rule val ui=createComposeRule()
  @Test fun libraryDetailSurvivesOtherTabAndSavedStateRecreation(){
    lateinit var nav:NavHostController
    lateinit var update:()->Unit
    val restoration=StateRestorationTester(ui)
    restoration.setContent {
      nav=rememberNavController()
      NavHost(nav,HomeRoute){
        composable<HomeRoute>{Text("home")};composable<LibraryRoute>{Text("library")};composable<CloudRoute>{Text("cloud")}
        composable<BrowseDetailRoute>{entry->
          val route=entry.toRoute<BrowseDetailRoute>();var position by rememberSaveable{mutableIntStateOf(0)}
          update={position=17};Text("${route.ownerTab}:${route.key}:$position")
        }
      }
    }
    ui.runOnIdle {nav.openTopLevel(LibraryRoute)}
    ui.runOnIdle {nav.navigate(BrowseDetailRoute("album","A",false,ownerTab="library"))}
    ui.runOnIdle {update()};ui.onNodeWithText("library:A:17").assertIsDisplayed()
    ui.runOnIdle {nav.openTopLevel(CloudRoute)};ui.onNodeWithText("cloud").assertIsDisplayed()
    restoration.emulateSavedInstanceStateRestore()
    ui.runOnIdle {nav.openTopLevel(LibraryRoute)};ui.onNodeWithText("library:A:17").assertIsDisplayed()
    ui.runOnIdle {nav.popBackStack()};ui.onNodeWithText("library").assertIsDisplayed()
  }
}
