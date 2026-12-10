use ropey::Rope;

/// Rope-backed text buffer designed for O(log N) edits on large files.
#[derive(Debug, Clone)]
pub struct TextBuffer {
    rope: Rope,
    version: u64,
}

impl Default for TextBuffer {
    fn default() -> Self {
        Self::new()
    }
}

impl TextBuffer {
    pub fn new() -> Self {
        Self {
            rope: Rope::new(),
            version: 0,
        }
    }

    pub fn from_str(text: &str) -> Self {
        Self {
            rope: Rope::from_str(text),
            version: 0,
        }
    }

    pub fn version(&self) -> u64 {
        self.version
    }

    pub fn len_chars(&self) -> usize {
        self.rope.len_chars()
    }

    pub fn line_count(&self) -> usize {
        self.rope.len_lines()
    }

    pub fn insert(&mut self, char_idx: usize, text: &str) {
        let clamped = char_idx.min(self.rope.len_chars());
        self.rope.insert(clamped, text);
        self.version += 1;
    }

    pub fn remove(&mut self, start_char: usize, end_char: usize) {
        let len = self.rope.len_chars();
        let start = start_char.min(len);
        let end = end_char.min(len);
        if start < end {
            self.rope.remove(start..end);
            self.version += 1;
        }
    }

    pub fn line(&self, line_idx: usize) -> Option<String> {
        if line_idx >= self.rope.len_lines() {
            return None;
        }
        Some(self.rope.line(line_idx).to_string())
    }

    /// Returns a slice of lines `[start_line..end_line)` for viewport rendering.
    pub fn viewport_lines(&self, start_line: usize, max_lines: usize) -> Vec<String> {
        let total = self.rope.len_lines();
        let start = start_line.min(total);
        let end = (start + max_lines).min(total);
        (start..end)
            .map(|i| self.rope.line(i).to_string())
            .collect()
    }

    pub fn to_string_full(&self) -> String {
        self.rope.to_string()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn basic_edit_and_viewport() {
        let mut buf = TextBuffer::from_str("fn main() {\n    println!(\"hello\");\n}\n");
        assert_eq!(buf.line_count(), 4);
        buf.insert(0, "// flint\n");
        assert_eq!(buf.version(), 1);
        assert_eq!(buf.line(0).as_deref(), Some("// flint\n"));
        assert_eq!(buf.viewport_lines(0, 2).len(), 2);

        buf.remove(0, 9);
        assert_eq!(buf.version(), 2);
        assert!(buf.to_string_full().starts_with("fn main()"));
    }
}
