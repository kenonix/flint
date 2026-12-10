#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GitChangeKind {
    Added,
    Modified,
    Deleted,
    Untracked,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct GitFileStatus {
    pub path: String,
    pub kind: GitChangeKind,
}

#[derive(Debug, Clone, Default)]
pub struct GitSummary {
    pub branch: String,
    pub changed_files: Vec<GitFileStatus>,
}
