# Third-party material

The app shows the same list, with the full license texts, under Settings → Sources and licenses.
The texts are in [`app/src/main/assets/licenses`](app/src/main/assets/licenses).

| Material | Used for | License |
| --- | --- | --- |
| [Make Me a Hanzi](https://github.com/skishore/makemeahanzi), `graphics.txt` | `strokes.idx`, `strokes.bin`, `medians.bin`, the app icon | [Arphic Public License](app/src/main/assets/licenses/arphic.txt) |
| [Make Me a Hanzi](https://github.com/skishore/makemeahanzi), `dictionary.txt` | `characters.tsv` | [GNU LGPL 3.0 or later](app/src/main/assets/licenses/lgpl-3.0.txt) |
| [Unihan database](https://www.unicode.org/charts/unihan.html) | the origin of many meanings and readings in `characters.tsv` | [Unicode License](app/src/main/assets/licenses/unicode.txt) |
| [Complete HSK Vocabulary](https://github.com/drkameleon/complete-hsk-vocabulary) | `courses.tsv`, `words.tsv`, word frequency and readings in `characters.tsv` | [MIT](app/src/main/assets/licenses/mit-hsk.txt) |
| [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) | translations in `words.tsv` | [CC BY-SA 4.0](app/src/main/assets/licenses/cc-by-sa-4.0.txt) |
| [Py-FSRS](https://github.com/open-spaced-repetition/py-fsrs) | the formulas and default parameters of the review scheduler, rewritten in Kotlin | [MIT](app/src/main/assets/licenses/mit-fsrs.txt) |
| AndroidX, Jetpack Compose, Material icons, Kotlin | libraries | [Apache 2.0](app/src/main/assets/licenses/apache-2.0.txt) |

## Changes

The data files in [`languages/chinese/data`](languages/chinese/data) were made in December 2026 from the
sources above by [`tools/build_chinese_data.py`](tools/build_chinese_data.py), which documents every change:

- **Strokes**: derived from the Arphic PL KaitiM GB and Arphic PL UKai fonts, copyright © 1999 Arphic
  Technology Co., Ltd. The y axis was flipped, coordinates were rounded, and the data was packed into a
  binary format. The changed files stay under the Arphic Public License.
- **Characters**: readings were merged and reordered by how often they occur, hints were reworded, and HSK
  levels, traditional forms and frequency were added. The file stays under the LGPL.
- **Words**: only common words were kept, and translations were shortened. The file is under CC BY-SA 4.0.
