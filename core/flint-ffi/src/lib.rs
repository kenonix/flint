use std::ffi::{CStr, CString};
use std::os::raw::c_char;

pub use flint_buffer::TextBuffer;
pub use flint_git::GitSummary;
pub use flint_lsp::LspManager;
pub use flint_pty::PtyConfig;
pub use flint_search::SearchMatch;
pub use flint_syntax::{HighlightSpan, TokenKind};

/// Opaque engine handle passed across FFI (Kotlin/Android JNI & Linux JNA/FFM).
pub struct FlintEngine {
    buffer: TextBuffer,
}

impl Default for FlintEngine {
    fn default() -> Self {
        Self {
            buffer: TextBuffer::new(),
        }
    }
}

impl FlintEngine {
    pub fn open_text(&mut self, content: &str) {
        self.buffer = TextBuffer::from_str(content);
    }

    pub fn line_count(&self) -> usize {
        self.buffer.line_count()
    }

    pub fn viewport_lines(&self, start_line: usize, max_lines: usize) -> Vec<String> {
        self.buffer.viewport_lines(start_line, max_lines)
    }
}

#[no_mangle]
pub extern "C" fn flint_engine_version() -> *const c_char {
    static VERSION: &[u8] = b"flint-core 0.1.0\0";
    VERSION.as_ptr() as *const c_char
}

#[no_mangle]
pub extern "C" fn flint_engine_new() -> *mut FlintEngine {
    Box::into_raw(Box::new(FlintEngine::default()))
}

/// # Safety
/// `ptr` must be a valid pointer returned by `flint_engine_new` and not previously freed.
#[no_mangle]
pub unsafe extern "C" fn flint_engine_free(ptr: *mut FlintEngine) {
    if !ptr.is_null() {
        drop(Box::from_raw(ptr));
    }
}

/// # Safety
/// `ptr` must be valid, and `content` must be a valid null-terminated UTF-8 C string.
#[no_mangle]
pub unsafe extern "C" fn flint_engine_open_text(ptr: *mut FlintEngine, content: *const c_char) -> usize {
    if ptr.is_null() || content.is_null() {
        return 0;
    }
    let engine = &mut *ptr;
    if let Ok(text) = CStr::from_ptr(content).to_str() {
        engine.open_text(text);
        return engine.line_count();
    }
    0
}

#[no_mangle]
pub extern "C" fn flint_string_free(s: *mut c_char) {
    if !s.is_null() {
        unsafe {
            drop(CString::from_raw(s));
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn engine_loads_text() {
        let mut engine = FlintEngine::default();
        engine.open_text("line 1\nline 2\nline 3");
        assert_eq!(engine.line_count(), 3);
        assert_eq!(engine.viewport_lines(1, 2), vec!["line 2\n", "line 3"]);
    }
}
