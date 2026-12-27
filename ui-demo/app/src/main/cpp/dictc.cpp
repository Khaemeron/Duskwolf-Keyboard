// SPDX-License-Identifier: GPL-3.0-only
// Turns the gzipped word lists into the app's dictionary files: dictc <lists> <out>
#include <zlib.h>

#include <cstdio>
#include <filesystem>
#include <fstream>
#include <sstream>

#include "dictionary.h"

int main(int argc, char** argv) {
  if (argc != 3) {
    fprintf(stderr, "usage: dictc <word list folder> <output folder>\n");
    return 2;
  }
  std::filesystem::create_directories(argv[2]);
  const std::string suffix = "_wordlist.combined.gz";
  for (const auto& item : std::filesystem::directory_iterator(argv[1])) {
    std::string name = item.path().filename().string();
    if (name.size() <= suffix.size() || !name.ends_with(suffix)) continue;
    // The app names Portuguese "pt".
    std::string language = name.substr(0, name.size() - suffix.size());
    language = language.substr(0, language.find('_'));
    gzFile in = gzopen(item.path().c_str(), "rb");
    if (!in) return 1;
    std::string text;
    char buffer[1 << 16];
    int count;
    while ((count = gzread(in, buffer, sizeof buffer)) > 0) text.append(buffer, count);
    gzclose(in);
    if (count < 0) return 1;
    std::istringstream lines(text);
    std::string built = delta::compile(lines);
    std::ofstream out(std::filesystem::path(argv[2]) / (language + ".fdict"), std::ios::binary);
    out.write(built.data(), built.size());
    if (!out) return 1;
  }
  return 0;
}
