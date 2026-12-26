// SPDX-License-Identifier: GPL-3.0-only
//! Turns the gzipped word lists into the app's dictionary files: `dictc <lists> <out>`.

use std::fs::File;
use std::io::{BufReader, BufWriter, Write};

fn main() -> std::io::Result<()> {
    let mut args = std::env::args_os().skip(1);
    let (Some(from), Some(to)) = (args.next(), args.next()) else {
        eprintln!("usage: dictc <word list folder> <output folder>");
        std::process::exit(2);
    };
    let to = std::path::PathBuf::from(to);
    std::fs::create_dir_all(&to)?;
    for item in std::fs::read_dir(from)? {
        let path = item?.path();
        let name = path.file_name().and_then(|n| n.to_str()).unwrap_or("");
        let Some(language) = name.strip_suffix("_wordlist.combined.gz") else {
            continue;
        };
        // The app names Portuguese "pt".
        let language = language.split('_').next().unwrap_or(language);
        let input = BufReader::new(flate2::read::GzDecoder::new(File::open(&path)?));
        let mut out = BufWriter::new(File::create(to.join(format!("{language}.fdict")))?);
        fenrir::dictionary::compile(input, &mut out)?;
        out.flush()?;
    }
    Ok(())
}
