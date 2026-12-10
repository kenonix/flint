#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SearchMatch {
    pub path: String,
    pub line_number: usize,
    pub column: usize,
    pub preview: String,
}

/// Placeholder workspace search API (to be backed by `ignore` + `rayon` + `nucleo`).
pub fn fuzzy_filter_paths<'a>(paths: &'a [String], query: &str) -> Vec<&'a String> {
    if query.is_empty() {
        return paths.iter().collect();
    }
    let needle = query.to_lowercase();
    paths
        .iter()
        .filter(|p| p.to_lowercase().contains(&needle))
        .collect()
}
