// SPDX-License-Identifier: GPL-3.0-only
//! Writes Kiba's six key and cursor sounds as 16-bit mono WAV files. No crates needed:
//! rustc -O tools/generate_sounds.rs -o /tmp/sounds && /tmp/sounds ui-demo/app/src/main/res/raw
use std::f64::consts::TAU;

const RATE: f64 = 44_100.0;

/// One decaying tone: start and end frequency, loudness and how fast it dies away.
struct Part {
    from: f64,
    to: f64,
    level: f64,
    decay: f64,
}

/// `noise` is a short burst of filtered hiss that gives a click its edge.
fn render(ms: f64, parts: &[Part], noise: f64) -> Vec<i16> {
    let count = (RATE * ms / 1000.0) as usize;
    let mut phases = vec![0.0; parts.len()];
    let (mut seed, mut last) = (0x2545_f491_u32, 0.0);
    let mut wave = Vec::with_capacity(count);
    for i in 0..count {
        let (t, seconds) = (i as f64 / count as f64, i as f64 / RATE);
        let mut value = 0.0;
        for (part, phase) in parts.iter().zip(phases.iter_mut()) {
            *phase += TAU * (part.from + (part.to - part.from) * t) / RATE;
            value += part.level * phase.sin() * (-seconds * part.decay).exp();
        }
        seed ^= seed << 13;
        seed ^= seed >> 17;
        seed ^= seed << 5;
        let hiss = seed as f64 / u32::MAX as f64 * 2.0 - 1.0;
        value += noise * (hiss - last) * 0.5 * (-seconds * 900.0).exp();
        last = hiss;
        // Ramp the first 0.3 ms in and the last tenth out, so nothing pops.
        let edge = (seconds / 0.0003).min(1.0) * ((1.0 - t) / 0.1).min(1.0);
        wave.push(value * edge);
    }
    // Every file peaks at the same level; the app sets the volume.
    let peak = wave.iter().fold(0.0_f64, |m, v| m.max(v.abs()));
    wave.iter().map(|v| (v / peak * 23_000.0) as i16).collect()
}

fn wav(samples: &[i16]) -> Vec<u8> {
    let data = samples.len() as u32 * 2;
    let mut out = Vec::new();
    out.extend_from_slice(b"RIFF");
    out.extend_from_slice(&(36 + data).to_le_bytes());
    out.extend_from_slice(b"WAVEfmt ");
    out.extend_from_slice(&16u32.to_le_bytes());
    out.extend_from_slice(&1u16.to_le_bytes()); // PCM
    out.extend_from_slice(&1u16.to_le_bytes()); // mono
    out.extend_from_slice(&(RATE as u32).to_le_bytes());
    out.extend_from_slice(&(RATE as u32 * 2).to_le_bytes());
    out.extend_from_slice(&2u16.to_le_bytes());
    out.extend_from_slice(&16u16.to_le_bytes());
    out.extend_from_slice(b"data");
    out.extend_from_slice(&data.to_le_bytes());
    for s in samples {
        out.extend_from_slice(&s.to_le_bytes());
    }
    out
}

fn part(from: f64, to: f64, level: f64, decay: f64) -> Part {
    Part { from, to, level, decay }
}

fn main() -> std::io::Result<()> {
    let folder = std::env::args().nth(1).expect("output folder");
    std::fs::create_dir_all(&folder)?;
    let sounds = [
        // A dry tick over a low knock, like a switch bottoming out.
        ("key_letter", render(24.0, &[part(190.0, 150.0, 1.0, 190.0), part(2200.0, 2200.0, 0.55, 520.0)], 0.45)),
        // Deep damped thock.
        ("key_space", render(25.0, &[part(280.0, 140.0, 1.0, 130.0), part(560.0, 300.0, 0.2, 260.0)], 0.1)),
        // Low click.
        ("key_delete", render(22.0, &[part(170.0, 140.0, 1.0, 190.0), part(1200.0, 1150.0, 0.55, 420.0)], 0.55)),
        // Glassy detent: two inharmonic partials.
        ("key_modifier", render(24.0, &[part(210.0, 170.0, 1.0, 180.0), part(1800.0, 1800.0, 0.5, 420.0)], 0.4)),
        // Mechanical snap: body plus transient.
        ("key_enter", render(38.0, &[part(160.0, 130.0, 1.0, 100.0), part(420.0, 380.0, 0.5, 140.0), part(2500.0, 2500.0, 0.6, 500.0)], 0.55)),
        // Click wheel: a very short, bright piezo tick.
        ("cursor_wheel", render(5.0, &[part(3400.0, 3400.0, 1.0, 1100.0), part(1900.0, 1900.0, 0.5, 900.0)], 0.9)),
    ];
    for (name, samples) in sounds {
        std::fs::write(format!("{folder}/{name}.wav"), wav(&samples))?;
    }
    Ok(())
}
