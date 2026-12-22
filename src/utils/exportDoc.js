/**
 * 论文查看器导出工具：把当前论文内容导出为可下载的 Word（.docx）与 PDF（.pdf）。
 * 纯前端实现，不依赖后端与第三方库。
 */

const PAGE_W = 794
const PAGE_H = 1123

function xmlEscape(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function pageLines(pg) {
  const out = []
  ;(pg?.blocks || []).forEach((b) => {
    if (!b) return
    if (b.t === 'table') {
      if (b.caption) out.push({ t: 'table-caption', text: b.caption })
      ;(b.rows || []).forEach((r) => out.push({ t: 'table-row', text: (r || []).join('  |  ') }))
    } else if (b.text != null) {
      out.push({ t: b.t || 'p', text: String(b.text) })
    }
  })
  return out
}

function safeName(paper, ext) {
  const raw = `${paper?.studentNo || ''}${paper?.studentNo && paper?.author ? '-' : ''}${paper?.author || ''}-${paper?.title || '论文'}`
  return raw.replace(/[\\/:*?"<>|\r\n]+/g, '_').slice(0, 80) + ext
}

/* ============================== Word (.docx) ============================== */

const CRC_TABLE = (() => {
  const table = new Uint32Array(256)
  for (let n = 0; n < 256; n++) {
    let c = n
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
    table[n] = c >>> 0
  }
  return table
})()

function crc32(u8) {
  let c = 0xffffffff
  for (let i = 0; i < u8.length; i++) c = CRC_TABLE[(c ^ u8[i]) & 0xff] ^ (c >>> 8)
  return (c ^ 0xffffffff) >>> 0
}

/** 把多个文件按“不压缩”方式打成标准 ZIP（Word 文档本质是 ZIP 包） */
function zipStore(files) {
  const enc = new TextEncoder()
  const parts = []
  const central = []
  let offset = 0
  const u16 = (n) => [n & 0xff, (n >>> 8) & 0xff]
  const u32 = (n) => [n & 0xff, (n >>> 8) & 0xff, (n >>> 16) & 0xff, (n >>> 24) & 0xff]
  const DOS_TIME = 0
  const DOS_DATE = (1 << 5) | 1 // 1980-01-01

  for (const f of files) {
    const name = enc.encode(f.name)
    const data = f.data
    const crc = crc32(data)
    const local = new Uint8Array([
      ...u32(0x04034b50), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(DOS_TIME), ...u16(DOS_DATE),
      ...u32(crc), ...u32(data.length), ...u32(data.length), ...u16(name.length), ...u16(0)
    ])
    parts.push(local, name, data)
    central.push(new Uint8Array([
      ...u32(0x02014b50), ...u16(20), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(DOS_TIME), ...u16(DOS_DATE),
      ...u32(crc), ...u32(data.length), ...u32(data.length), ...u16(name.length), ...u16(0), ...u16(0),
      ...u16(0), ...u16(0), ...u32(0), ...u32(offset)
    ]), name)
    offset += local.length + name.length + data.length
  }

  const centralStart = offset
  let centralSize = 0
  for (const c of central) {
    parts.push(c)
    centralSize += c.length
  }
  const count = files.length
  const eocd = new Uint8Array([
    ...u32(0x06054b50), ...u16(0), ...u16(0), ...u16(count), ...u16(count),
    ...u32(centralSize), ...u32(centralStart), ...u16(0)
  ])
  parts.push(eocd)
  return new Blob(parts, { type: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' })
}

function wordParagraph(block) {
  const t = block.t
  const text = xmlEscape(block.text)
  if (!text) return ''
  const isTitle = t === 'title'
  const isCenter = isTitle || t === 'center' || t === 'meta' || t === 'table-caption'
  const isHeading = t === 'h1' || t === 'h2'
  const isTableRow = t === 'table-row' || t === 'table-caption'
  const isKeywords = t === 'keywords'
  const size = isTitle ? 36 : t === 'h1' ? 30 : t === 'h2' ? 26 : t === 'center' ? 26 : isTableRow ? 22 : 24
  const align = isCenter ? 'center' : 'both'
  const spacing = isTitle ? '<w:spacing w:before="240" w:after="240" w:line="360" w:lineRule="auto"/>'
    : isHeading ? '<w:spacing w:before="240" w:after="120" w:line="360" w:lineRule="auto"/>'
      : t === 'p' ? '<w:spacing w:after="80" w:line="360" w:lineRule="auto"/><w:ind w:firstLine="480"/>'
        : '<w:spacing w:after="60" w:line="320" w:lineRule="auto"/>'
  const bold = isTitle || isHeading || isKeywords || t === 'table-caption' ? '<w:b/>' : ''
  const font = '<w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:eastAsia="宋体"/>'
  const runPr = `<w:rPr>${font}${bold}<w:sz w:val="${size}"/><w:szCs w:val="${size}"/></w:rPr>`
  return `<w:p><w:pPr><w:jc w:val="${align}"/>${spacing}</w:pPr><w:r>${runPr}<w:t xml:space="preserve">${text}</w:t></w:r></w:p>`
}

export function buildDocxBlob(paper, pages) {
  const enc = new TextEncoder()
  const body = []
  ;(pages || []).forEach((pg, pi) => {
    if (pi > 0) body.push('<w:p><w:r><w:br w:type="page"/></w:r></w:p>')
    pageLines(pg).forEach((b) => body.push(wordParagraph(b)))
  })
  const documentXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>${body.join('')}<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr></w:body></w:document>`
  const contentTypes = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>`
  const rels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>`

  return zipStore([
    { name: '[Content_Types].xml', data: enc.encode(contentTypes) },
    { name: '_rels/.rels', data: enc.encode(rels) },
    { name: 'word/document.xml', data: enc.encode(documentXml) }
  ])
}

/* ============================== PDF (.pdf) ============================== */

const BLOCK_STYLE = {
  center: { size: 15, bold: true, align: 'center', after: 10 },
  title: { size: 24, bold: true, align: 'center', after: 14 },
  meta: { size: 12, bold: false, align: 'center', after: 6 },
  h1: { size: 18, bold: true, align: 'center', before: 18, after: 10 },
  h2: { size: 15, bold: true, align: 'left', before: 14, after: 8 },
  p: { size: 13, bold: false, align: 'justify', after: 8 },
  keywords: { size: 12, bold: true, align: 'left', after: 8 },
  'table-caption': { size: 12, bold: true, align: 'center', after: 4 },
  'table-row': { size: 11, bold: false, align: 'left', after: 3 }
}

function wrapLines(ctx, text, maxWidth) {
  const paragraphs = String(text).split(/\n/)
  const lines = []
  paragraphs.forEach((para) => {
    if (!para) {
      lines.push('')
      return
    }
    let line = ''
    const tokens = para.match(/[A-Za-z0-9]+(?:[.'’-][A-Za-z0-9]+)*|\s+|./gu) || []
    const pushLine = () => {
      lines.push(line.replace(/\s+$/, ''))
      line = ''
    }
    for (const tok of tokens) {
      if (/^\s+$/.test(tok)) {
        if (line) line += ' '
        continue
      }
      if (line && ctx.measureText(line + tok).width > maxWidth) {
        pushLine()
        line = tok
      } else if (!line && ctx.measureText(tok).width > maxWidth) {
        // 超长英文单词 / 连续字符按字符拆行
        for (const ch of tok) {
          if (line && ctx.measureText(line + ch).width > maxWidth) pushLine()
          line += ch
        }
      } else {
        line += tok
      }
    }
    if (line.trim()) lines.push(line)
  })
  return lines
}

function toBlob(canvas) {
  return new Promise((resolve, reject) => {
    if (canvas.toBlob) {
      canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('canvas export failed'))), 'image/jpeg', 0.86)
    } else {
      try {
        const bin = atob(canvas.toDataURL('image/jpeg', 0.86).split(',')[1])
        const u8 = new Uint8Array(bin.length)
        for (let i = 0; i < bin.length; i++) u8[i] = bin.charCodeAt(i)
        resolve(new Blob([u8], { type: 'image/jpeg' }))
      } catch (e) {
        reject(e)
      }
    }
  })
}

export async function buildPdfBlob(paper, pages) {
  if (typeof document === 'undefined') throw new Error('当前环境不支持导出 PDF')

  const MARGIN_X = 64
  const MARGIN_TOP = 64
  const MARGIN_BOTTOM = 62
  const maxW = PAGE_W - MARGIN_X * 2
  const SCALE = 1.5
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(PAGE_W * SCALE)
  canvas.height = Math.round(PAGE_H * SCALE)
  const ctx = canvas.getContext('2d')
  if (!ctx) throw new Error('无法创建画布')

  // 1) 分页 + 计算每行文本位置
  const pdfPages = [[]]
  let y = MARGIN_TOP
  const newPage = () => {
    pdfPages.push([])
    y = MARGIN_TOP
  }
  ;(pages || []).forEach((pg) => {
    pageLines(pg).forEach((b) => {
      const st = BLOCK_STYLE[b.t] || BLOCK_STYLE.p
      const font = `${st.bold ? '700' : '400'} ${st.size}px "Times New Roman", "SimSun", "Songti SC", "Microsoft YaHei", serif`
      ctx.font = font
      if (st.before && y > MARGIN_TOP) y += st.before
      const lines = wrapLines(ctx, b.text, maxW)
      const lh = Math.round(st.size * (b.t === 'p' ? 1.8 : 1.55))
      lines.forEach((line, li) => {
        if (y + lh > PAGE_H - MARGIN_BOTTOM) newPage()
        const x = st.align === 'center' ? PAGE_W / 2 : MARGIN_X
        const maxLineW = ctx.measureText(line).width
        const justify = st.align === 'justify' && li < lines.length - 1 && line.length > 1
        pdfPages[pdfPages.length - 1].push({
          text: line,
          x,
          y: y + st.size,
          font,
          align: st.align === 'center' ? 'center' : 'left',
          justifyGap: justify ? Math.max(0, (maxW - maxLineW) / (line.length - 1)) : 0
        })
        y += lh
      })
      y += st.after || 0
    })
    // 与阅读器一致：每页之间换页
    newPage()
  })
  if (pdfPages.length > 1 && !pdfPages[pdfPages.length - 1].length) pdfPages.pop()
  if (!pdfPages[0].length && pdfPages.length > 1) pdfPages.shift()

  // 2) 逐页渲染成 JPEG
  const images = []
  for (let pi = 0; pi < pdfPages.length; pi++) {
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.fillStyle = '#ffffff'
    ctx.fillRect(0, 0, canvas.width, canvas.height)
    ctx.scale(SCALE, SCALE)
    ctx.fillStyle = '#111111'
    ctx.textBaseline = 'top'
    pdfPages[pi].forEach((op) => {
      ctx.font = op.font
      ctx.textAlign = op.align
      if (op.justifyGap > 0 && op.align === 'left') {
        // 两端对齐：逐字绘制并拉开间距
        let x = op.x
        ctx.textAlign = 'left'
        let i = 0
        for (const ch of op.text) {
          ctx.fillText(ch, x, op.y)
          x += ctx.measureText(ch).width + op.justifyGap
          i++
        }
      } else {
        ctx.fillText(op.text, op.x, op.y)
      }
    })
    // 页脚页码
    ctx.fillStyle = '#888888'
    ctx.font = '400 10px "Times New Roman", serif'
    ctx.textAlign = 'center'
    ctx.fillText(`- ${pi + 1} / ${pdfPages.length} -`, PAGE_W / 2, PAGE_H - 34)

    const blob = await toBlob(canvas)
    images.push({ bytes: new Uint8Array(await blob.arrayBuffer()), w: canvas.width, h: canvas.height })
    // 释放画布占用
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.clearRect(0, 0, canvas.width, canvas.height)
  }

  // 3) 组装标准 PDF（每页嵌入一张 JPEG）
  const enc = new TextEncoder()
  const chunks = []
  let length = 0
  const add = (part) => {
    const bytes = typeof part === 'string' ? enc.encode(part) : part
    chunks.push(bytes)
    length += bytes.length
  }
  const offsets = []
  const beginObj = (id) => {
    offsets[id] = length
    add(`${id} 0 obj\n`)
  }
  const endObj = () => add('\nendobj\n')

  add('%PDF-1.4\n%\xE2\xE3\xCF\xD3\n')

  beginObj(1)
  add('<< /Type /Catalog /Pages 2 0 R >>')
  endObj()

  const kids = images.map((_, i) => `${3 + i * 3} 0 R`).join(' ')
  beginObj(2)
  add(`<< /Type /Pages /Kids [${kids}] /Count ${images.length} >>`)
  endObj()

  images.forEach((img, i) => {
    const pageId = 3 + i * 3
    const imgId = pageId + 1
    const contentId = pageId + 2

    beginObj(pageId)
    add(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595.28 841.89] /Resources << /XObject << /Im0 ${imgId} 0 R >> >> /Contents ${contentId} 0 R >>`)
    endObj()

    beginObj(imgId)
    add(`<< /Type /XObject /Subtype /Image /Width ${img.w} /Height ${img.h} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${img.bytes.length} >>\nstream\n`)
    add(img.bytes)
    add('\nendstream')
    endObj()

    const content = 'q\n595.28 0 0 841.89 0 0 cm\n/Im0 Do\nQ\n'
    beginObj(contentId)
    add(`<< /Length ${content.length} >>\nstream\n${content}\nendstream`)
    endObj()
  })

  const xrefOffset = length
  const size = 3 + images.length * 3
  let xref = `xref\n0 ${size}\n0000000000 65535 f \n`
  for (let id = 1; id < size; id++) {
    xref += `${String(offsets[id] || 0).padStart(10, '0')} 00000 n \n`
  }
  add(xref)
  add(`trailer\n<< /Size ${size} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`)

  return new Blob(chunks, { type: 'application/pdf' })
}

export { safeName }