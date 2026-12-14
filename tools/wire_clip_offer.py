"""Apply the edits the writer cannot transmit, with every replacement asserted.

ConfigScreen.kt is 195,734 bytes and strings.xml is 271 KB. The writer that made
this branch replaces whole files, so those two and the two CI trigger lines are
applied here, inside Actions. Any replacement whose expected text is not found
stops the job before anything is written.
"""
import pathlib
import sys

CONFIG = "app/src/main/java/com/cuscus/ffmpeggui/ConfigScreen.kt"
STRINGS = "app/src/main/res/values/strings.xml"
BUILD = ".github/workflows/build-check.yml"

OLD_BLOCK = (
    "                    // Nothing of this tool exists without a clip: say so rather than\n"
    "                    // leave the panel empty, which reads as broken.\n"
    "                    Text(stringResource(R.string.panel_pick_clip), style = MaterialTheme.typography.bodySmall)\n"
)


def offer_block(tool: str) -> str:
    return (
        "                    // Nothing of this tool exists without a clip, so offer a clip\n"
        "                    // it can change instead of a sentence that goes nowhere.\n"
        f"                    ClipOnlyPanelOffer(ClipOnlyTool.{tool}, EditorTool.{tool}.labelRes, timeline.clips, clipAtPlayhead, {{ clip ->\n"
        "                        sources.firstOrNull { it.id == clip.sourceId }?.isStill == true\n"
        "                    }, { id -> selectClip(id) })\n"
    )


def one(path: str, old: str, new: str) -> None:
    p = pathlib.Path(path)
    text = p.read_text()
    found = text.count(old)
    if found != 1:
        sys.exit(f"{path}: expected 1 match, found {found}: {old.splitlines()[0][:70]!r}")
    p.write_text(text.replace(old, new, 1))
    print(f"ok {path}: 1 replaced")


def main() -> None:
    p = pathlib.Path(CONFIG)
    text = p.read_text()
    parts = text.split(OLD_BLOCK)
    if len(parts) != 4:
        sys.exit(f"{CONFIG}: expected the dead-end block 3 times, found {len(parts) - 1}")
    p.write_text(
        parts[0]
        + offer_block("TRANSITION")
        + parts[1]
        + offer_block("FRAMING")
        + parts[2]
        + offer_block("MOTION")
        + parts[3]
    )
    print(f"ok {CONFIG}: 3 dead ends wired")

    one(
        CONFIG,
        "import com.cuscus.ffmpeggui.core.timeline.Timeline\n",
        "import com.cuscus.ffmpeggui.core.timeline.Timeline\nimport com.cuscus.ffmpeggui.core.editing.ClipOnlyTool\n",
    )

    one(
        STRINGS,
        '    <string name="panel_pick_clip">Select a clip on the timeline to change that clip only.</string>\n',
        '    <string name="panel_pick_clip">Select a clip on the timeline to change that clip only.</string>\n'
        '    <string name="clip_offer_pick">%1$s works on one clip. Pick the one to change:</string>\n'
        '    <string name="clip_offer_switch">Switch to Clip %1$d</string>\n'
        '    <string name="clip_offer_no_clips">There are no clips to change yet.</string>\n'
        '    <string name="clip_offer_needs_picture">Motion only works on a still picture, and this video has none.</string>\n'
        '    <string name="clip_offer_needs_next">A transition needs a clip after this one, and this video has only one clip.</string>\n',
    )

    one(
        BUILD,
        "      - watermark-proof-and-labels\n",
        "      - watermark-proof-and-labels\n      # Pally's A1 branch, until it is merged.\n      - test/pally-offer\n",
    )


main()
