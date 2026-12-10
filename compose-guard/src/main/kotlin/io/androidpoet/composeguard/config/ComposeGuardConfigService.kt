/*
 * Designed and developed by 2025 androidpoet (Ranbir Singh)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.androidpoet.composeguard.config

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SimpleModificationTracker
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent
import com.intellij.psi.PsiFile
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

@Service(Service.Level.PROJECT)
public class ComposeGuardConfigService(project: Project) : Disposable {

  public val modificationTracker: SimpleModificationTracker = SimpleModificationTracker()

  private val cache = ConcurrentHashMap<String, ComposeGuardConfig>()

  init {
    project.messageBus.connect(this).subscribe(
      VirtualFileManager.VFS_CHANGES,
      object : BulkFileListener {
        override fun after(events: MutableList<out VFileEvent>) {
          if (events.any { it.touchesEditorConfig() }) invalidate()
        }
      },
    )
  }

  public fun configFor(file: PsiFile): ComposeGuardConfig {
    val directory = (file.virtualFile ?: file.viewProvider.virtualFile).parent ?: return ComposeGuardConfig.EMPTY
    return cache.getOrPut(directory.path) { load(directory) }
  }

  public fun invalidate() {
    cache.clear()
    modificationTracker.incModificationCount()
  }

  private fun load(directory: VirtualFile): ComposeGuardConfig {
    val chain = mutableListOf<Map<String, String>>()
    var current: VirtualFile? = directory
    while (current != null) {
      val editorConfig = current.findChild(EDITORCONFIG)
      if (editorConfig != null && !editorConfig.isDirectory) {
        val parsed = try {
          EditorConfigParser.parse(VfsUtilCore.loadText(editorConfig))
        } catch (e: IOException) {
          null
        }
        if (parsed != null) {
          chain.add(parsed.properties)
          if (parsed.isRoot) break
        }
      }
      current = current.parent
    }
    if (chain.isEmpty()) return ComposeGuardConfig.EMPTY
    val merged = LinkedHashMap<String, String>()
    for (properties in chain.asReversed()) merged.putAll(properties)
    return ComposeGuardConfig.fromProperties(merged)
  }

  override fun dispose() {
    cache.clear()
  }

  private fun VFileEvent.touchesEditorConfig(): Boolean {
    if (path.endsWith("/$EDITORCONFIG") || path == EDITORCONFIG) return true
    return this is VFilePropertyChangeEvent && (oldValue == EDITORCONFIG || newValue == EDITORCONFIG)
  }

  public companion object {
    private const val EDITORCONFIG = ".editorconfig"

    public fun getInstance(project: Project): ComposeGuardConfigService = project.service()
  }
}
