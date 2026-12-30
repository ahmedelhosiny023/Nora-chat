package com.manzouma.app.docs

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A presentation as a real .pptx (plan item 96): a title slide and one slide per section, each
 * with its heading and its lines, right to left for Arabic.
 *
 * It is an Office Open XML package written by hand, the same way the Word file is: the parts
 * PowerPoint reads, the relationships between them, and nothing else. No library, no network.
 */
object SlideWriter {

    /** One slide: a heading and the lines under it. */
    class Slide(val title: String, val lines: List<String>)

    fun write(slides: List<Slide>, dest: File, title: String = ""): File {
        dest.parentFile?.mkdirs()
        val all = ArrayList<Slide>()
        if (title.isNotBlank()) all.add(Slide(title, emptyList()))
        all.addAll(slides)
        if (all.isEmpty()) all.add(Slide("", emptyList()))
        val count = all.size
        ZipOutputStream(dest.outputStream()).use { zip ->
            put(zip, "[Content_Types].xml", contentTypes(count))
            put(zip, "_rels/.rels", rootRels())
            put(zip, "ppt/presentation.xml", presentation(count))
            put(zip, "ppt/_rels/presentation.xml.rels", presentationRels(count))
            put(zip, "ppt/slideMasters/slideMaster1.xml", slideMaster())
            put(zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels())
            put(zip, "ppt/slideLayouts/slideLayout1.xml", slideLayout())
            put(zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels())
            put(zip, "ppt/theme/theme1.xml", theme())
            all.forEachIndexed { index, slide ->
                put(zip, "ppt/slides/slide${index + 1}.xml", slideXml(slide))
                put(zip, "ppt/slides/_rels/slide${index + 1}.xml.rels", slideRels())
            }
        }
        return dest
    }

    private fun put(zip: ZipOutputStream, path: String, text: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes(count: Int): String {
        val slides = (1..count).joinToString("") { index ->
            """<Override PartName="/ppt/slides/slide$index.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
$slides
</Types>"""
    }

    private fun rootRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

    private fun presentation(count: Int): String {
        val ids = (1..count).joinToString("") { index ->
            """<p:sldId id="${255 + index}" r:id="rId${index + 1}"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
<p:sldIdLst>$ids</p:sldIdLst>
<p:sldSz cx="9144000" cy="5143500"/>
<p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""
    }

    private fun presentationRels(count: Int): String {
        val slides = (1..count).joinToString("") { index ->
            """<Relationship Id="rId${index + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$index.xml"/>"""
        }
        val masterId = count + 2
        val themeId = count + 3
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
$slides
<Relationship Id="rId$masterId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>
</Relationships>"""
    }

    private fun slideMaster(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
<p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

    private fun slideMasterRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

    private fun slideLayout(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
<p:cSld name="Title and Content"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""

    private fun slideLayoutRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

    private fun slideRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""

    /** One slide: the heading on top, the lines under it, right to left. */
    private fun slideXml(slide: Slide): String {
        val body = StringBuilder()
        body.append(textBox(2, slide.title, 838200, 365125, 4000000, 1325563, size = 3200, bold = true))
        if (slide.lines.isNotEmpty()) {
            body.append(
                textBox(
                    3,
                    slide.lines.joinToString("\n"),
                    838200,
                    1825625,
                    6000000,
                    3000000,
                    size = 2000,
                    bold = false
                )
            )
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
<p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>
$body
</p:spTree></p:cSld></p:sld>"""
    }

    private fun textBox(
        id: Int,
        text: String,
        x: Int,
        y: Int,
        cx: Int,
        cy: Int,
        size: Int,
        bold: Boolean
    ): String {
        val paragraphs = text.split('\n').joinToString("") { line ->
            """<a:p><a:pPr algn="r"/><a:r><a:rPr lang="ar-SA" sz="$size" b="${if (bold) 1 else 0}"/><a:t>${escape(line)}</a:t></a:r></a:p>"""
        }
        return """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="Text $id"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
<p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
<p:txBody><a:bodyPr wrap="square"><a:rtl/></a:bodyPr><a:lstStyle/>$paragraphs</p:txBody></p:sp>"""
    }

    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun theme(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Nora">
<a:themeElements>
<a:clrScheme name="Nora"><a:dk1><a:srgbClr val="0B1A24"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1><a:dk2><a:srgbClr val="0B1220"/></a:dk2><a:lt2><a:srgbClr val="F2F6F8"/></a:lt2><a:accent1><a:srgbClr val="35D6F2"/></a:accent1><a:accent2><a:srgbClr val="7C6CFF"/></a:accent2><a:accent3><a:srgbClr val="46E0A0"/></a:accent3><a:accent4><a:srgbClr val="FFB4A9"/></a:accent4><a:accent5><a:srgbClr val="FFD166"/></a:accent5><a:accent6><a:srgbClr val="9AA7B2"/></a:accent6><a:hlink><a:srgbClr val="35D6F2"/></a:hlink><a:folHlink><a:srgbClr val="7C6CFF"/></a:folHlink></a:clrScheme>
<a:fontScheme name="Nora"><a:majorFont><a:latin typeface="Cairo"/><a:ea typeface=""/><a:cs typeface="Cairo"/></a:majorFont><a:minorFont><a:latin typeface="Cairo"/><a:ea typeface=""/><a:cs typeface="Cairo"/></a:minorFont></a:fontScheme>
<a:fmtScheme name="Nora"><a:fillStyleLst><a:solidFill><a:schemeClr val="accent1"/></a:solidFill><a:solidFill><a:schemeClr val="accent2"/></a:solidFill><a:solidFill><a:schemeClr val="accent3"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></a:ln><a:ln w="25400"><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></a:ln><a:ln w="38100"><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="lt1"/></a:solidFill><a:solidFill><a:schemeClr val="lt2"/></a:solidFill><a:solidFill><a:schemeClr val="dk1"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
</a:themeElements>
</a:theme>"""
}
