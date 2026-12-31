"""Robi z tekstów z cases.json pliki do pomiaru odczytu zdjęć i skanów.

Uruchomienie z katalogu projektu: python evaluation/recipe-texts/make_files.py
Zapisuje obrazy, skany PDF i files.json w target/recipe-files. Wymaga biblioteki Pillow i czcionek Windows.
To zdjęcia udawane: przekrzywione, rozmyte, z cieniem i szumem, ale nie zrobione prawdziwym telefonem.
"""
import json
import os
import random
import textwrap

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

OUT = "target/recipe-files"
FONTS = {"print": "georgia.ttf", "photo": "georgia.ttf", "dark": "arial.ttf", "handwriting": "segoepr.ttf", "scan": "arial.ttf"}


def draw(text, font_name, size=34, width=62):
    font = ImageFont.truetype(f"C:/Windows/Fonts/{font_name}", size)
    lines = [part for line in text.splitlines() for part in (textwrap.wrap(line, width) or [""])]
    step = int(size * 1.6)
    page = Image.new("RGB", (int(max(font.getlength(line) for line in lines)) + 200, step * len(lines) + 200), "#fbf8f0")
    pen = ImageDraw.Draw(page)
    for index, line in enumerate(lines):
        pen.text((100, 100 + index * step), line, "#222222", font)
    return page


def shadow(page, darkness):
    """Ciemniej w prawym dolnym rogu, jak pod ręką z telefonem."""
    slope = Image.linear_gradient("L").rotate(35, expand=True).resize(page.size)
    light = slope.point(lambda value: 255 - int(value * darkness))
    return ImageChops.multiply(page, Image.merge("RGB", [light] * 3))


def photograph(page, rng, blur, darkness, noise):
    width, height = page.size
    shift = [rng.uniform(0.02, 0.06) for _ in range(8)]
    corners = (-shift[0] * width, -shift[1] * height, -shift[2] * width, height * (1 + shift[3]),
               width * (1 + shift[4]), height * (1 + shift[5]), width * (1 + shift[6]), -shift[7] * height)
    photo = page.transform(page.size, Image.Transform.QUAD, corners, Image.Resampling.BICUBIC, fillcolor="#6b5a48")
    photo = photo.rotate(rng.uniform(-6, 6), Image.Resampling.BICUBIC, expand=True, fillcolor="#6b5a48")
    photo = shadow(photo, darkness).filter(ImageFilter.GaussianBlur(blur))
    grain = Image.effect_noise(photo.size, noise)
    return ImageChops.add(photo, Image.merge("RGB", [grain] * 3), offset=-128)


def main():
    os.makedirs(OUT, exist_ok=True)
    with open("evaluation/recipe-texts/cases.json", encoding="utf8") as file:
        cases = json.load(file)
    kinds = list(FONTS)
    for case in cases:
        kind = kinds[case["id"] % len(kinds)]
        rng = random.Random(case["id"])
        page = draw(case.pop("text"), FONTS[kind])
        if kind == "photo":
            page = photograph(page, rng, 1.0, 0.4, 14)
        elif kind == "dark":
            page = photograph(page, rng, 1.8, 0.7, 24)
        elif kind == "handwriting":
            page = photograph(page, rng, 0.8, 0.3, 10)
        case["kind"] = kind
        case["file"] = f"{OUT}/{case['id']}.{'pdf' if kind == 'scan' else 'jpg'}"
        page.save(case["file"], quality=80, **({"resolution": 150} if kind == "scan" else {}))
    with open(f"{OUT}/files.json", "w", encoding="utf8") as file:
        json.dump(cases, file, ensure_ascii=False)


if __name__ == "__main__":
    main()
