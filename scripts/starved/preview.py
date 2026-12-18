"""Contact sheets of frames or clips, for review only (written to the given folder, never into the mod)."""
import sys
from PIL import Image, ImageDraw
import starved_rig as rig
import starved_pose as P


def sheet(poses, path, labels=None, views=(-90, -35, 25), size=(360, 300), scale=4.6):
    cols = len(poses)
    img = Image.new('RGB', (size[0] * cols, size[1] * len(views)), (40, 44, 50))
    d = ImageDraw.Draw(img)
    for i, pose in enumerate(poses):
        for j, yaw in enumerate(views):
            img.paste(rig.render(pose, yaw=yaw, size=size, scale=scale, center=(0, 16, 10)), (i * size[0], j * size[1]))
        if labels:
            d.text((i * size[0] + 6, 4), labels[i], fill=(240, 240, 240))
    img.save(path)


def strip(poses, path, labels=None, yaw=-90, size=(420, 330), scale=5.0, cols=4):
    rows = (len(poses) + cols - 1) // cols
    img = Image.new('RGB', (size[0] * cols, size[1] * rows), (40, 44, 50))
    d = ImageDraw.Draw(img)
    for i, pose in enumerate(poses):
        x, y = (i % cols) * size[0], (i // cols) * size[1]
        img.paste(rig.render(pose, yaw=yaw, size=size, scale=scale, center=(0, 15, 4)), (x, y))
        if labels:
            d.text((x + 6, y + 4), labels[i], fill=(240, 240, 240))
    img.save(path)
