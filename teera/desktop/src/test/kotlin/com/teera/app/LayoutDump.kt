package com.teera.app

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.text.TextLayoutResult
import java.io.File
import java.util.zip.GZIPOutputStream

/**
 * The alignment check (Dec 26): beside each render picture, where every word, button and
 * picture really is, read from Compose's own layout and semantics trees, not guessed from pixels.
 * Writes <picture>.layout.json.gz; teera/ci/align/check.py reads it and finds overlaps, cut text,
 * things outside the screen or their box, and rows that do not line up.
 *
 * Only when asked (-Pteera.audit=1), so the ordinary render runs are unchanged.
 */
internal val auditOn: Boolean = System.getProperty("teera.audit")?.let { it.isNotBlank() && it != "false" } == true

/** For tests run with ComposeUiTest: every root (the screen, and each dialog or menu layer). */
internal fun SemanticsNodeInteractionsProvider.auditLayout(file: File) {
    if (!auditOn) return
    runCatching {
        val roots = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        LayoutDump.write(roots, file, "test")
    }.onFailure { LayoutDump.fail(file, it) }
}

/** For pictures drawn with ImageComposeScene (the table views): its roots found by reflection. */
internal fun auditScene(scene: Any, file: File) {
    if (!auditOn) return
    runCatching {
        val roots = LayoutDump.sceneRoots(scene)
        LayoutDump.write(roots, file, "scene")
    }.onFailure { LayoutDump.fail(file, it) }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal object LayoutDump {
    private val keep = listOf(
        "Painter", "Draw", "Background", "Border", "Text", "Clip", "GraphicsLayer", "Scroll", "Shadow",
        "Canvas", "Icon", "Image", "Clickable", "Selectable", "Toggleable", "Alpha", "Offset", "Rotate", "Scale",
    )

    fun fail(file: File, e: Throwable) {
        File(file.parentFile, file.nameWithoutExtension + ".layout-error.txt").writeText(e.stackTraceToString())
    }

    // ---------- tiny JSON writer ----------
    private fun q(s: String): String {
        val b = StringBuilder("\"")
        for (c in s) when {
            c == '"' -> b.append("\\\"")
            c == '\\' -> b.append("\\\\")
            c == '\n' -> b.append("\\n")
            c == '\r' -> b.append("\\r")
            c == '\t' -> b.append("\\t")
            c < ' ' -> b.append("\\u%04x".format(c.code))
            else -> b.append(c)
        }
        return b.append('"').toString()
    }
    private fun n(f: Float): String = if (f.isNaN() || f.isInfinite()) "0" else "%.1f".format(java.util.Locale.ROOT, f)
    private fun rect(l: Float, t: Float, r: Float, b: Float) = "[${n(l)},${n(t)},${n(r)},${n(b)}]"
    private fun rectOf(c: LayoutCoordinates): String? {
        if (!c.isAttached) return null
        val p = c.positionInWindow()
        return rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
    }

    // ---------- reflection helpers (Compose keeps these internal) ----------
    private val notes = linkedSetOf<String>()

    private val childMethod = HashMap<Class<*>, java.lang.reflect.Method?>()
    private val semIdMethod = HashMap<Class<*>, java.lang.reflect.Method?>()

    private fun asList(v: Any?): List<*>? = when (v) {
        is List<*> -> v
        null -> null
        else -> v.javaClass.methods.firstOrNull { it.name == "asMutableList" && it.parameterCount == 0 }?.invoke(v) as? List<*>
    }

    private fun childrenOf(info: LayoutInfo): List<LayoutInfo>? {
        val cls = info.javaClass
        val cached = childMethod[cls]
        if (cached != null) return asList(cached.invoke(info))?.filterIsInstance<LayoutInfo>()
        if (childMethod.containsKey(cls)) return null
        val all = (cls.methods + cls.declaredMethods).filter { it.parameterCount == 0 }
        // Drawing order first (zIndex counts), so a later node is one drawn over an earlier one.
        for (prefix in listOf("getZSortedChildren", "getChildren", "getFoldedChildren")) {
            for (m in all.filter { it.name.startsWith(prefix) }) {
                val list = runCatching { m.isAccessible = true; asList(m.invoke(info)) }.getOrNull() ?: continue
                childMethod[cls] = m
                notes += "children via ${cls.simpleName}.${m.name}"
                return list.filterIsInstance<LayoutInfo>()
            }
        }
        childMethod[cls] = null
        notes += "no children method on ${cls.name}: " + all.map { it.name }.filter { "hild" in it }.distinct()
        return null
    }

    private fun semanticsIdOf(info: LayoutInfo): Int {
        val cls = info.javaClass
        val m = semIdMethod.getOrPut(cls) {
            ((cls.methods + cls.declaredMethods).firstOrNull { it.name.startsWith("getSemanticsId") && it.parameterCount == 0 })
                ?.also { it.isAccessible = true }
        } ?: return -1
        return runCatching { (m.invoke(info) as Number).toInt() }.getOrDefault(-1)
    }

    private val alphaMethod = HashMap<Class<*>, java.lang.reflect.Method?>()
    private val clipMethod = HashMap<Class<*>, java.lang.reflect.Method?>()

    private fun alphaOf(element: Any): Float? {
        blockLayer(element)?.let { return it.first }
        val m = alphaMethod.getOrPut(element.javaClass) {
            element.javaClass.methods.firstOrNull { it.name == "getAlpha" && it.parameterCount == 0 }
        } ?: return null
        return runCatching { (m.invoke(element) as? Number)?.toFloat() }.getOrNull()
    }

    /**
     * graphicsLayer { alpha = ... } (a lambda: fades, pagers, AnimatedVisibility): run the lambda
     * on a fresh scope and read what it sets, as the frame would.
     */
    private val scopeClass: Class<*>? by lazy {
        runCatching { Class.forName("androidx.compose.ui.graphics.ReusableGraphicsLayerScope") }.getOrNull()
    }

    private fun blockLayer(element: Any): Pair<Float, Boolean>? {
        if (!element.javaClass.simpleName.contains("BlockGraphicsLayer")) return null
        return runCatching {
            val f = element.javaClass.declaredFields.first { kotlin.jvm.functions.Function1::class.java.isAssignableFrom(it.type) }
            f.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val block = f.get(element) as (Any) -> Unit
            val ctor = scopeClass!!.declaredConstructors.first { it.parameterCount == 0 }
            ctor.isAccessible = true
            val scope = ctor.newInstance()
            block(scope)
            val a = (scopeClass!!.methods.first { it.name == "getAlpha" && it.parameterCount == 0 }.invoke(scope) as Number).toFloat()
            val c = scopeClass!!.methods.firstOrNull { it.name == "getClip" && it.parameterCount == 0 }?.invoke(scope) as? Boolean ?: false
            a to c
        }.onFailure { notes += "graphicsLayer lambda not read: $it" }.getOrNull()
    }

    /** graphicsLayer(clip = true), which is also what Modifier.clip(shape) and clipToBounds() are. */
    private fun clipOf(element: Any): Boolean? {
        blockLayer(element)?.let { return it.second }
        val m = clipMethod.getOrPut(element.javaClass) {
            element.javaClass.methods.firstOrNull { it.name == "getClip" && it.parameterCount == 0 }
        } ?: return null
        return runCatching { m.invoke(element) as? Boolean }.getOrNull()
    }

    private val transparentMethod: java.lang.reflect.Method? by lazy {
        SemanticsNode::class.java.declaredMethods.firstOrNull { it.name.startsWith("isTransparent") && it.parameterCount == 0 }
            ?.also { it.isAccessible = true }
    }

    private fun transparent(node: SemanticsNode): Boolean? =
        transparentMethod?.let { m -> runCatching { m.invoke(node) as Boolean }.getOrNull() }

    fun sceneRoots(scene: Any): List<SemanticsNode> {
        val found = mutableListOf<SemanticsNode>()
        val seen = HashSet<Any>()
        fun dig(o: Any?, depth: Int) {
            if (o == null || depth > 4 || !seen.add(o)) return
            // A RootForTest (or anything with a semantics owner).
            val owner = o.javaClass.methods.firstOrNull { it.name == "getSemanticsOwner" && it.parameterCount == 0 }
            if (owner != null) {
                runCatching {
                    val so = owner.invoke(o)
                    val root = so.javaClass.methods.first { it.name == "getUnmergedRootSemanticsNode" }.invoke(so) as SemanticsNode
                    found += root; notes += "scene root via ${o.javaClass.simpleName}"
                    return
                }
            }
            if (o is Collection<*>) { o.forEach { dig(it, depth + 1) }; return }
            if (o is Map<*, *>) { o.values.forEach { dig(it, depth + 1) }; return }
            var c: Class<*>? = o.javaClass
            while (c != null && c.name.startsWith("androidx.compose")) {
                for (f in c.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(f.modifiers) || f.type.isPrimitive) continue
                    val tn = f.type.name
                    if (!(tn.contains("Scene") || tn.contains("Owner") || tn.contains("Root") || tn.contains("Layer") ||
                            tn.startsWith("java.util") || tn.contains("Collection") || tn.contains("List") || tn.contains("Set") || tn.contains("Map"))) continue
                    runCatching { f.isAccessible = true; dig(f.get(o), depth + 1) }
                }
                c = c.superclass
            }
        }
        dig(scene, 0)
        if (found.isEmpty()) error("no semantics roots found in ${scene.javaClass.name}")
        return found.distinctBy { System.identityHashCode(it.layoutInfo) }
    }

    // ---------- the dump ----------
    fun write(roots: List<SemanticsNode>, file: File, how: String) {
        notes.clear()
        val sb = StringBuilder()
        sb.append("{\"name\":").append(q(file.nameWithoutExtension)).append(",\"how\":").append(q(how))
        sb.append(",\"roots\":[")
        roots.forEachIndexed { ri, root ->
            if (ri > 0) sb.append(',')
            val rp = root.positionInWindow
            sb.append("{\"i\":$ri,\"rect\":").append(rect(rp.x, rp.y, rp.x + root.size.width, rp.y + root.size.height))
            sb.append(",\"density\":").append(n(root.layoutInfo.density.density))
            // Layout tree: every placed node, with the modifiers that draw, clip or move.
            sb.append(",\"layout\":[")
            var first = true
            var nextId = 0
            fun walk(info: LayoutInfo, parent: Int, depth: Int) {
                val id = nextId++
                if (!info.isPlaced || !info.isAttached) return
                val r = rectOf(info.coordinates) ?: return
                if (!first) sb.append(',')
                first = false
                sb.append("{\"id\":$id,\"p\":$parent,\"s\":${semanticsIdOf(info)},\"r\":$r,\"d\":${n(info.density.density)},\"f\":${n(info.density.fontScale)}")
                val mods = info.getModifierInfo()
                val kept = mods.filter { mi -> val cn = mi.modifier.javaClass.simpleName; keep.any { it in cn } }
                if (kept.isNotEmpty()) {
                    sb.append(",\"m\":[")
                    kept.forEachIndexed { k, mi ->
                        if (k > 0) sb.append(',')
                        val cn = mi.modifier.javaClass.simpleName
                        sb.append("[").append(q(cn)).append(',').append(rectOf(mi.coordinates) ?: "null")
                        val a = alphaOf(mi.modifier); val cl = clipOf(mi.modifier)
                        if (a != null || cl != null) sb.append(',').append(n(a ?: 1f)).append(',').append(if (cl == true) 1 else 0)
                        sb.append(']')
                    }
                    sb.append(']')
                }
                sb.append('}')
                if (depth < 400) childrenOf(info)?.forEach { walk(it, id, depth + 1) }
            }
            runCatching { walk(root.layoutInfo, -1, 0) }.onFailure { notes += "layout walk failed: $it" }
            sb.append(']')
            // Semantics tree: the words, buttons and pictures, with each text's real lines.
            sb.append(",\"sem\":[")
            var firstS = true
            fun walkS(node: SemanticsNode, parent: Int) {
                val c = node.config
                val pos = node.positionInWindow
                if (!firstS) sb.append(',')
                firstS = false
                sb.append("{\"id\":${node.id},\"p\":$parent,\"r\":").append(rect(pos.x, pos.y, pos.x + node.size.width, pos.y + node.size.height))
                c.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.let { sb.append(",\"text\":").append(q(it)) }
                c.getOrNull(SemanticsProperties.EditableText)?.text?.let { sb.append(",\"edit\":").append(q(it)) }
                c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.let { sb.append(",\"desc\":").append(q(it)) }
                c.getOrNull(SemanticsProperties.TestTag)?.let { sb.append(",\"tag\":").append(q(it)) }
                c.getOrNull(SemanticsProperties.Role)?.let { sb.append(",\"role\":").append(q(it.toString())) }
                if (c.getOrNull(SemanticsActions.OnClick) != null) sb.append(",\"click\":1")
                if (c.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null) sb.append(",\"vscroll\":1")
                if (c.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null) sb.append(",\"hscroll\":1")
                if (c.getOrNull(SemanticsProperties.InvisibleToUser) != null) sb.append(",\"hidden\":1")
                if (transparent(node) == true) sb.append(",\"transparent\":1")
                val results = mutableListOf<TextLayoutResult>()
                runCatching { c.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
                results.firstOrNull()?.let { t ->
                    sb.append(",\"tl\":{\"size\":[${t.size.width},${t.size.height}]")
                    sb.append(",\"ow\":${if (t.didOverflowWidth) 1 else 0},\"oh\":${if (t.didOverflowHeight) 1 else 0}")
                    sb.append(",\"ph\":${n(t.multiParagraph.height)},\"pw\":${n(t.multiParagraph.width)}")
                    sb.append(",\"max\":${t.layoutInput.maxLines},\"over\":").append(q(t.layoutInput.overflow.toString()))
                    sb.append(",\"fs\":${n(t.layoutInput.style.fontSize.value)}")
                    sb.append(",\"lines\":[")
                    for (i in 0 until t.lineCount) {
                        if (i > 0) sb.append(',')
                        sb.append("[").append(n(pos.x + t.getLineLeft(i))).append(',').append(n(pos.y + t.getLineTop(i))).append(',')
                            .append(n(pos.x + t.getLineRight(i))).append(',').append(n(pos.y + t.getLineBottom(i))).append(',')
                            .append(if (t.isLineEllipsized(i)) 1 else 0).append(']')
                    }
                    sb.append("]}")
                }
                sb.append('}')
                node.children.forEach { walkS(it, node.id) }
            }
            runCatching { walkS(root, -1) }.onFailure { notes += "semantics walk failed: $it" }
            sb.append("]}")
        }
        sb.append("],\"notes\":[").append(notes.joinToString(",") { q(it) }).append("]}")
        GZIPOutputStream(File(file.parentFile, file.nameWithoutExtension + ".layout.json.gz").outputStream()).use {
            it.write(sb.toString().toByteArray(Charsets.UTF_8))
        }
    }
}

/**
 * ImageIO.write for the render tests, with the layout written beside the picture when the
 * alignment check is on. Extra layers of the same moment (menus, dialogs) and motion frames are
 * left out: the first picture's dump already holds every layer.
 */
internal fun SemanticsNodeInteractionsProvider.auditWrite(image: java.awt.image.RenderedImage, format: String, file: File): Boolean {
    val n = file.nameWithoutExtension
    val extraLayer = Regex("-layer\\d+$").containsMatchIn(n) || Regex("^whats-new-[1-9]\\d*$").matches(n)
    if (!extraLayer && file.parentFile?.name != "motion") auditLayout(file)
    return javax.imageio.ImageIO.write(image, format, file)
}
