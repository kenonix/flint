/// Semantic token kind mapped to OpenWork-inspired editor syntax palette.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum TokenKind {
    Plain = 0,
    Keyword = 1,
    Type = 2,
    String = 3,
    Comment = 4,
    Number = 5,
    Function = 6,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct HighlightSpan {
    pub start_byte: usize,
    pub end_byte: usize,
    pub kind: TokenKind,
}

/// Placeholder line highlighter until incremental Tree-sitter queries are wired.
pub fn highlight_line(line: &str) -> Vec<HighlightSpan> {
    let trimmed = line.trim_start();
    if trimmed.starts_with("//") {
        return vec![HighlightSpan {
            start_byte: 0,
            end_byte: line.len(),
            kind: TokenKind::Comment,
        }];
    }
    Vec::new()
}
