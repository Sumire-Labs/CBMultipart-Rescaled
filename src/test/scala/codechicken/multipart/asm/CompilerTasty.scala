package codechicken.multipart.asm

import dotty.tools.dotc.core.tasty.TastyUnpickler
import dotty.tools.dotc.core.tasty.TastyUnpickler.{NameTable, SectionUnpickler}
import dotty.tools.tasty.{TastyReader as ByteReader}

/** Reads TASTy containers with the Scala compiler, as the reference for [[TastySections]]. */
object CompilerTasty {
    // The compiler prints the signature of overloaded methods; TastySections leaves it out.
    private def plain(name: String): String = {
        val signature = name.indexOf("[with sig Signature(")
        if (signature < 0) name else name.substring(0, signature)
    }

    /** Describes the first difference, or returns null when both readers agree. */
    def difference(bytes: Array[Byte]): String = {
        val ours = new TastySections(bytes)
        new TastyUnpickler(bytes).unpickle(new SectionUnpickler[String]("ASTs") {
            override def unpickle(reader: ByteReader, names: NameTable): String = {
                val expected = names.contents.map(name => plain(name.toString)).toIndexedSeq
                val section = ours.section("ASTs").orNull
                if (section == null) "ASTs section is missing"
                else if (section.startAddr != reader.startAddr || section.endAddr != reader.endAddr ||
                    section.base != reader.base) "ASTs section has different bounds"
                else if (ours.names.size != expected.size) s"${ours.names.size} names instead of ${expected.size}"
                else expected.indices.find(i => ours.names(i) != expected(i))
                    .map(i => s"name $i is '${ours.names(i)}' instead of '${expected(i)}'").orNull
            }
        }).getOrElse(if (ours.section("ASTs").isEmpty) null else "unexpected ASTs section")
    }
}
