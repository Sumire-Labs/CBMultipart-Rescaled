package codechicken.multipart.asm

import dotty.tools.tasty.{TastyHeaderUnpickler, TastyReader as ByteReader}
import dotty.tools.tasty.TastyBuffer.NameRef
import dotty.tools.tasty.TastyFormat.NameTags.*
import java.nio.charset.StandardCharsets
import scala.collection.mutable

/**
 * The container of a TASTy file: its header, name table and sections.
 *
 * Only tasty-core is needed here. The compiler's own TastyUnpickler does the same job, but it would mean
 * shipping all of scala3-compiler in the mod jar.
 */
private[asm] final class TastySections(bytes: Array[Byte]) {
    private val reader = new ByteReader(bytes)
    private val nameTable = mutable.ArrayBuffer[String]()
    // Where the last part of a qualified name starts; 0 for other names.
    private val selectorStarts = mutable.ArrayBuffer[Int]()
    private val sections = mutable.HashMap[String, ByteReader]()

    // Rejects files that are not TASTy or need a newer Scala version.
    new TastyHeaderUnpickler(reader).readFullHeader()
    readNames()
    readSections()

    def names: collection.IndexedSeq[String] = nameTable

    def name(ref: NameRef): String = nameTable(ref.index)

    def section(name: String): Option[ByteReader] = sections.get(name)

    private def readNames(): Unit = {
        val end = reader.readEnd()
        while (reader.currentAddr.index < end.index) nameTable += readNameEntry()
    }

    private def readSections(): Unit = {
        while (!reader.isAtEnd) {
            val sectionName = readName()
            val end = reader.readEnd()
            val start = reader.currentAddr.index
            // Addresses inside a section count from its first byte.
            sections(sectionName) = new ByteReader(bytes, start, end.index, start)
            reader.goto(end)
        }
    }

    private def readName(): String = name(reader.readNameRef())

    private def qualified(separator: String): String = {
        val prefix = readName() + separator
        selectorStarts += prefix.length
        prefix + readName()
    }

    /** Accessor prefixes go before the last part of a qualified name: Owner$$super$method. */
    private def prefixed(prefix: String): String = {
        val ref = reader.readNameRef()
        val (owner, selector) = name(ref).splitAt(selectorStarts(ref.index))
        owner + prefix + selector
    }

    private def readNameEntry(): String = {
        val tag = reader.readByte()
        val end = reader.readEnd()
        val result = tag match {
            case UTF8 =>
                val start = reader.currentAddr.index
                new String(bytes, start, end.index - start, StandardCharsets.UTF_8)
            case QUALIFIED => qualified(".")
            case EXPANDED => qualified("$$")
            case EXPANDPREFIX => qualified("$")
            case UNIQUE =>
                val separator = readName()
                val number = reader.readNat()
                val original = if (reader.currentAddr.index < end.index) readName() else ""
                uniqueName(original, separator, number)
            case DEFAULTGETTER =>
                val method = readName()
                (if (method == "<init>") "$lessinit$greater" else method) + "$default$" + (reader.readNat() + 1)
            case SUPERACCESSOR => prefixed("super$")
            case INLINEACCESSOR => prefixed("inline$")
            case BODYRETAINER => readName() + "$retainedBody"
            case OBJECTCLASS => readName() + "$"
            // Class headers never depend on the signature of an overloaded method.
            case SIGNED | TARGETSIGNED => readName()
            case _ => throw new IllegalArgumentException("Unknown TASTy name tag " + tag)
        }
        if (selectorStarts.size == nameTable.size) selectorStarts += 0
        reader.goto(end)
        result
    }

    private def uniqueName(original: String, separator: String, number: Int): String = {
        // The compiler replaces characters that are illegal in JVM names.
        val safe = original.map(c => if ("<>".indexOf(c) >= 0) '$' else c)
        separator match {
            case "$" if original.isEmpty => "$" + number + "$"
            case "contextual$" if original.nonEmpty => safe
            case _ => safe + separator + number
        }
    }
}
