package ngga.ring.printer.util.preview

import ngga.ring.printer.util.escpos.ESCPosConfig

fun PreviewResult.Companion.from(
    blocks: List<PreviewBlock>,
    config: ESCPosConfig,
    bytes: ByteArray
): PreviewResult {
    val virtualLines = ESCPosVirtualRenderer.render(bytes, config.charsPerLine)
    val asciiArt = ESCPosVirtualRenderer.toAsciiArt(virtualLines, config.charsPerLine)
    return PreviewResult.buildResult(blocks, virtualLines, asciiArt, config, bytes.size)
}

fun PreviewResult.Companion.from(
    blocks: List<PreviewBlock>,
    config: ESCPosConfig
): PreviewResult {
    val virtualLines = blocks.toVirtualLines(config.charsPerLine)
    val asciiArt = ESCPosVirtualRenderer.toAsciiArt(virtualLines, config.charsPerLine)
    return PreviewResult.buildResult(blocks, virtualLines, asciiArt, config, 0)
}
