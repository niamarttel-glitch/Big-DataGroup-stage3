#!/usr/bin/env python3
"""Generates a deterministic synthetic corpus laid out like Project Gutenberg.

Why: Gutenberg rate-limits (HTTP 503) and the same corpus must be used in every
benchmark and fault test. The output is identical on every machine for the same arguments.

Usage:
  python scripts/make_sample_corpus.py --count 20 --out corpus
  python -m http.server 8000 --directory corpus
  # then start the workers with:
  #   GUTENBERG_BASE_URL=http://localhost:8000/cache/epub
"""
import argparse
import hashlib
import random
from pathlib import Path

AUTHORS = ["Ada Quinn", "Boris Vale", "Clara Moon"]
LANGUAGES = ["English", "Spanish"]
COMMON = ("the of and to in a is that for it as was with be by on not he this are "
          "or his from at which but have an had they you were their one all we can her "
          "has there been if more when will would who so no").split()
TOPICS = {
    0: "lighthouse harbor storm captain anchor",
    1: "orchard harvest cider barn meadow",
    2: "telescope comet orbit observatory nebula",
    3: "violin concerto rehearsal conductor sonata",
    4: "glacier summit expedition crampon blizzard",
}


def make_book(book_id: int, words: int) -> str:
    rng = random.Random(book_id)
    topic = TOPICS[book_id % len(TOPICS)].split()
    author = AUTHORS[book_id % len(AUTHORS)]
    language = LANGUAGES[book_id % len(LANGUAGES)]
    year = 1990 + (book_id % 30)
    header = (
        f"The Project Gutenberg eBook of Sample Book {book_id}\n\n"
        f"Title: Sample Book {book_id}\n"
        f"Author: {author}\n"
        f"Release Date: January 1, {year} [eBook #{book_id}]\n"
        f"Language: {language}\n\n"
    )
    body_words = []
    for _ in range(words):
        pool = topic if rng.random() < 0.15 else COMMON
        body_words.append(rng.choice(pool))
    lines = [" ".join(body_words[i:i + 12]) for i in range(0, len(body_words), 12)]
    return (header + "*** START OF THE PROJECT GUTENBERG EBOOK SAMPLE ***\n\n"
            + "\n".join(lines)
            + "\n\n*** END OF THE PROJECT GUTENBERG EBOOK SAMPLE ***\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--count", type=int, default=20)
    parser.add_argument("--first-id", type=int, default=1001)
    parser.add_argument("--words", type=int, default=20000)
    parser.add_argument("--out", default="corpus")
    args = parser.parse_args()

    manifest = []
    for book_id in range(args.first_id, args.first_id + args.count):
        text = make_book(book_id, args.words)
        folder = Path(args.out) / "cache" / "epub" / str(book_id)
        folder.mkdir(parents=True, exist_ok=True)
        (folder / f"pg{book_id}.txt").write_text(text, encoding="utf-8", newline="\n")
        manifest.append(f"{book_id}\t{hashlib.sha256(text.encode('utf-8')).hexdigest()}")
    Path(args.out, "MANIFEST.tsv").write_text("\n".join(manifest) + "\n", encoding="utf-8")
    print(f"Wrote {args.count} books to {args.out} (ids {args.first_id}..{args.first_id + args.count - 1})")


if __name__ == "__main__":
    main()
