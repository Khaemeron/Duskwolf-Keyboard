// SPDX-License-Identifier: GPL-3.0-only
//! JNI entry points for RustDictionary.java.

use crate::dictionary::Dictionary;
use crate::fold::fold;
use crate::suggest::{suggest, Keys};
use jni::objects::{JClass, JFloatArray, JIntArray, JObjectArray, JString};
use jni::sys::{jboolean, jlong, jobjectArray};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

struct Open {
    dictionary: Dictionary<memmap2::Mmap>,
    keys: Keys,
}

fn text(env: &mut JNIEnv, value: &JString) -> Option<String> {
    Some(env.get_string(value).ok()?.into())
}

fn ints(env: &mut JNIEnv, array: &JIntArray) -> Option<Vec<i32>> {
    let mut out = vec![0; env.get_array_length(array).ok()? as usize];
    env.get_int_array_region(array, 0, &mut out).ok()?;
    Some(out)
}

#[no_mangle]
pub extern "system" fn Java_hu_keyboard_proof_RustDictionary_openNative(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jlong {
    catch_unwind(AssertUnwindSafe(|| -> Option<jlong> {
        let file = std::fs::File::open(text(&mut env, &path)?).ok()?;
        // Safety: the app writes each dictionary once, under a new name, and never changes it.
        let map = unsafe { memmap2::Mmap::map(&file) }.ok()?;
        let open = Open {
            dictionary: Dictionary::open(map)?,
            keys: Keys::default(),
        };
        Some(Box::into_raw(Box::new(open)) as jlong)
    }))
    .ok()
    .flatten()
    .unwrap_or(0)
}

/// # Safety
/// `handle` came from `openNative` and is not used again; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_closeNative(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        drop(Box::from_raw(handle as *mut Open));
    }
}

/// # Safety
/// `handle` came from `openNative` and is still open; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_layoutNative(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    codes: JIntArray,
    rects: JIntArray,
) {
    let Some(open) = (handle as *mut Open).as_mut() else {
        return;
    };
    let _ = catch_unwind(AssertUnwindSafe(|| {
        if let (Some(codes), Some(rects)) = (ints(&mut env, &codes), ints(&mut env, &rects)) {
            open.keys = Keys::new(&codes, &rects);
        }
    }));
}

/// # Safety
/// `handle` came from `openNative` and is still open; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_containsNative(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    word: JString,
) -> jboolean {
    let Some(open) = (handle as *const Open).as_ref() else {
        return 0;
    };
    catch_unwind(AssertUnwindSafe(|| {
        text(&mut env, &word).is_some_and(|w| open.dictionary.contains(&w))
    }))
    .unwrap_or(false) as jboolean
}

/// Fills `chances` with the likelihood of each letter from a to z following `word`.
///
/// # Safety
/// `handle` came from `openNative` and is still open; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_nextLettersNative(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    word: JString,
    chances: JFloatArray,
) {
    let Some(open) = (handle as *const Open).as_ref() else {
        return;
    };
    let _ = catch_unwind(AssertUnwindSafe(|| {
        let word = text(&mut env, &word)?;
        let values = open.dictionary.next_letters(&fold(&word));
        env.set_float_array_region(&chances, 0, &values).ok()
    }));
}

/// The swipe word list, one word per line, most frequent first.
///
/// # Safety
/// `handle` came from `openNative` and is still open; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_swipeWordsNative(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    limit: jni::sys::jint,
) -> jni::sys::jstring {
    let Some(open) = (handle as *const Open).as_ref() else {
        return std::ptr::null_mut();
    };
    catch_unwind(AssertUnwindSafe(|| -> Option<jni::sys::jstring> {
        let words = open.dictionary.swipe_words(limit.max(0) as usize);
        Some(env.new_string(words.join("\n")).ok()?.into_raw())
    }))
    .ok()
    .flatten()
    .unwrap_or(std::ptr::null_mut())
}

/// Returns the words, and fills `confidence` and `score` in the same order.
///
/// # Safety
/// `handle` came from `openNative` and is still open; Java holds its lock.
#[no_mangle]
pub unsafe extern "system" fn Java_hu_keyboard_proof_RustDictionary_suggestNative(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    word: JString,
    x: JIntArray,
    y: JIntArray,
    previous: JString,
    confidence: JFloatArray,
    score: JIntArray,
) -> jobjectArray {
    let Some(open) = (handle as *const Open).as_ref() else {
        return std::ptr::null_mut();
    };
    catch_unwind(AssertUnwindSafe(|| -> Option<jobjectArray> {
        let word = text(&mut env, &word)?;
        let previous = text(&mut env, &previous)?;
        let (x, y) = (ints(&mut env, &x)?, ints(&mut env, &y)?);
        let found = suggest(&open.dictionary, &open.keys, &word, &x, &y, &previous);
        let words: JObjectArray = env
            .new_object_array(
                found.len() as i32,
                "java/lang/String",
                jni::objects::JObject::null(),
            )
            .ok()?;
        for (i, s) in found.iter().enumerate() {
            let value = env.new_string(&s.word).ok()?;
            env.set_object_array_element(&words, i as i32, &value)
                .ok()?;
            env.delete_local_ref(value).ok()?;
        }
        let values: Vec<f32> = found.iter().map(|s| s.confidence).collect();
        let scores: Vec<i32> = found.iter().map(|s| s.score).collect();
        env.set_float_array_region(&confidence, 0, &values).ok()?;
        env.set_int_array_region(&score, 0, &scores).ok()?;
        Some(words.into_raw())
    }))
    .ok()
    .flatten()
    .unwrap_or(std::ptr::null_mut())
}
