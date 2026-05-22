package com.example.utils

object TextFormatter {
    fun formatAsCleanPoints(text: String): String {
        if (text.isBlank()) return ""

        // 1. Safe, extremely fast non-backtracking code block removal
        var cleaned = removeCodeBlocks(text)

        // 2. Remove raw JSON block if it exists
        cleaned = removeJsonBraceBlocks(cleaned)

        // 3. Line-by-line cleaning of Markdown signs, stars, backticks, quotes
        val lines = cleaned.lines().map { it.trim() }
        val processedLines = mutableListOf<String>()

        for (line in lines) {
            if (line.isEmpty()) continue

            // Filter out JSON keys, separators and headers
            val lowercaseLine = line.lowercase()
            val headerPatternsToRemove = listOf(
                "## key fields",
                "key fields (json)",
                "json_fields",
                "---",
                "## json representation",
                "## json object",
                "\"vehicle\":",
                "\"fine\":",
                "\"violation\":",
                "\"duedate\":"
            )
            
            if (headerPatternsToRemove.any { lowercaseLine == it || lowercaseLine.contains(it) }) {
                continue
            }
            if (lowercaseLine == "{" || lowercaseLine == "}" || (lowercaseLine.startsWith("\"") && lowercaseLine.endsWith(","))) {
                continue
            }

            var temp = line
            
            // Clean markdown bullet symbols or markdown headers
            if (temp.startsWith("•") || temp.startsWith("-") || temp.startsWith("*") || temp.startsWith("+")) {
                var startIndex = 1
                while (startIndex < temp.length && (temp[startIndex] == ' ' || temp[startIndex] == '\t')) {
                    startIndex++
                }
                temp = if (startIndex < temp.length) temp.substring(startIndex) else ""
                temp = "• " + temp
            } else if (temp.startsWith("#")) {
                var startIndex = 0
                while (startIndex < temp.length && temp[startIndex] == '#') {
                    startIndex++
                }
                while (startIndex < temp.length && (temp[startIndex] == ' ' || temp[startIndex] == '\t')) {
                    startIndex++
                }
                temp = if (startIndex < temp.length) temp.substring(startIndex) else ""
            }

            // Remove formatting markers
            temp = temp.replace("**", "")
            temp = temp.replace("*", "")
            temp = temp.replace("_", "")
            temp = temp.replace("`", "")
            temp = temp.trim('"', '\'')

            val trimmedTemp = temp.trim()
            if (trimmedTemp.isEmpty() || trimmedTemp == "•") continue

            // Standardize bullet points
            if (trimmedTemp.startsWith("•")) {
                var content = trimmedTemp.substring(1).trim()
                if (content.isNotEmpty()) {
                    content = content.replaceFirstChar { it.uppercase() }
                    processedLines.add("• $content")
                }
            } else {
                processedLines.add(trimmedTemp)
            }
        }

        val result = processedLines.joinToString("\n")
        return removeConsecutiveLines(result)
    }

    private fun removeCodeBlocks(text: String): String {
        val result = java.lang.StringBuilder()
        var currentIndex = 0
        while (currentIndex < text.length) {
            val startIndex = text.indexOf("```", currentIndex)
            if (startIndex == -1) {
                result.append(text.substring(currentIndex))
                break
            }
            result.append(text.substring(currentIndex, startIndex))
            val endIndex = text.indexOf("```", startIndex + 3)
            if (endIndex == -1) {
                break
            }
            currentIndex = endIndex + 3
        }
        return result.toString()
    }

    private fun removeJsonBraceBlocks(text: String): String {
        if (!text.contains("\"vehicle\"") && !text.contains("\"fine\"") && !text.contains("\"violation\"")) {
            return text
        }
        val startBrace = text.indexOf("{")
        val endBrace = text.lastIndexOf("}")
        if (startBrace != -1 && endBrace != -1 && endBrace > startBrace) {
            return text.substring(0, startBrace) + text.substring(endBrace + 1)
        }
        return text
    }

    private fun removeConsecutiveLines(text: String): String {
        val lines = text.lines()
        val cleanedLines = mutableListOf<String>()
        var consecutiveEmptyCount = 0
        for (line in lines) {
            if (line.isBlank()) {
                consecutiveEmptyCount++
                if (consecutiveEmptyCount <= 1) {
                    cleanedLines.add("")
                }
            } else {
                consecutiveEmptyCount = 0
                cleanedLines.add(line)
            }
        }
        return cleanedLines.joinToString("\n").trim()
    }
}
