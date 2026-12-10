#[derive(Debug, Clone)]
pub struct PtyConfig {
    pub shell: String,
    pub cwd: String,
    pub cols: u16,
    pub rows: u16,
}

impl Default for PtyConfig {
    fn default() -> Self {
        Self {
            shell: "/bin/bash".to_string(),
            cwd: ".".to_string(),
            cols: 120,
            rows: 32,
        }
    }
}
