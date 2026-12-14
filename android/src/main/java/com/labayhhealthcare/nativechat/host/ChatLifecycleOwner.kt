package com.labayhhealthcare.nativechat.host

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Lifecycle for the ComposeView inside a glass view.
 *
 * Without it, Compose binds to the nearest view tree owner, which inside react-native-screens is
 * the screen Fragment's view lifecycle. That lifecycle is destroyed whenever a screen is detached
 * (switching tabs, pushing a screen), which disposes the glass for good. This owner instead lives
 * as long as the React view: started while attached and destroyed when React drops the view.
 * While attached it follows the app into the background and back, so what checks on resume
 * (a permission turned on in Settings) sees the return.
 */
internal class ChatLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {

  private val registry = LifecycleRegistry(this)
  private val savedStateController = SavedStateRegistryController.create(this)

  override val lifecycle: Lifecycle
    get() = registry

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateController.savedStateRegistry

  init {
    savedStateController.performAttach()
    savedStateController.performRestore(null)
    registry.currentState = Lifecycle.State.CREATED
  }

  fun install(view: View) {
    view.setViewTreeLifecycleOwner(this)
    view.setViewTreeSavedStateRegistryOwner(this)
  }

  private var attached = false
  private val app get() = ProcessLifecycleOwner.get().lifecycle
  private val followApp = LifecycleEventObserver { _, _ -> update() }

  fun onAttached() {
    attached = true
    app.addObserver(followApp)
    update()
  }

  fun onDetached() {
    attached = false
    app.removeObserver(followApp)
    update()
  }

  fun destroy() {
    app.removeObserver(followApp)
    registry.currentState = Lifecycle.State.DESTROYED
  }

  private fun update() {
    if (registry.currentState == Lifecycle.State.DESTROYED) return
    registry.currentState = if (attached) maxOf(app.currentState, Lifecycle.State.CREATED) else Lifecycle.State.CREATED
  }
}
