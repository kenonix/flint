package dev.flint.editorview

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import dev.flint.designsystem.FlintColors

enum class CodeLanguage(val displayName: String) {
    Rust("Rust"),
    Kotlin("Kotlin"),
    Toml("TOML"),
    Plain("Plain Text"),
}

private val rustKeywords = setOf(
    "fn", "let", "mut", "pub", "struct", "enum", "impl", "trait", "use", "mod",
    "return", "if", "else", "match", "for", "while", "loop", "in", "as", "self",
    "Self", "true", "false", "const", "static", "unsafe", "async", "await", "where",
)

private val kotlinKeywords = setOf(
    "fun", "val", "var", "class", "data", "object", "interface", "package", "import",
    "return", "if", "else", "when", "for", "while", "in", "is", "as", "this",
    "true", "false", "null", "private", "public", "internal", "override", "expect", "actual",
)

/**
 * Lightweight tokenizer for immediate syntax highlighting in the editor
 * (ready to be swapped with Rust Tree-sitter spans).
 */
class SyntaxHighlightTransformation(
    private val language: CodeLanguage,
    private val colors: FlintColors,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = highlightCode(text.text, language, colors)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

fun highlightCode(code: String, language: CodeLanguage, colors: FlintColors): AnnotatedString {
    if (language == CodeLanguage.Plain) return AnnotatedString(code)

    val keywords = when (language) {
        CodeLanguage.Rust -> rustKeywords
        CodeLanguage.Kotlin -> kotlinKeywords
        else -> emptySet()
    }

    return buildAnnotatedString {
        append(code)
        var i = 0
        val n = code.length

        while (i < n) {
            val c = code[i]

            // Line comments: // or # (for TOML)
            if ((c == '/' && i + 1 < n && code[i + 1] == '/') ||
                (language == CodeLanguage.Toml && c == '#')
            ) {
                val start = i
                while (i < n && code[i] != '\n') i++
                addStyle(SpanStyle(color = colors.syntaxComment), start, i)
                continue
            }

            // Strings
            if (c == '"') {
                val start = i
                i++
                while (i < n && code[i] != '"') {
                    if (code[i] == '\\' && i + 1 < n) i++
                    i++
                }
                if (i < n) i++
                addStyle(SpanStyle(color = colors.syntaxString), start, i)
                continue
            }

            // TOML section headers [workspace]
            if (language == CodeLanguage.Toml && c == '[') {
                val start = i
                while (i < n && code[i] != ']' && code[i] != '\n') i++
                if (i < n && code[i] == ']') i++
                addStyle(SpanStyle(color = colors.syntaxKeyword), start, i)
                continue
            }

            // Annotations @Composable or Rust attributes #[...]
            if (c == '@') {
                val start = i
                i++
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                addStyle(SpanStyle(color = colors.syntaxAnnotation), start, i)
                continue
            }

            // Numbers
            if (c.isDigit() && (i == 0 || !code[i - 1].isLetterOrDigit())) {
                val start = i
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '.' || code[i] == '_')) i++
                addStyle(SpanStyle(color = colors.syntaxNumber), start, i)
                continue
            }

            // Identifiers / Keywords / Types
            if (c.isLetter() || c == '_') {
                val start = i
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                val word = code.substring(start, i)
                when {
                    word in keywords -> {
                        addStyle(SpanStyle(color = colors.syntaxKeyword), start, i)
                    }
                    word.first().isUpperCase() -> {
                        addStyle(SpanStyle(color = colors.syntaxType), start, i)
                    }
                    i < n && code[i] == '(' -> {
                        addStyle(SpanStyle(color = colors.syntaxFunction), start, i)
                    }
                }
                continue
            }

            i++
        }
    }
}
