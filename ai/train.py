"""Trains the small net that recognises a button again, and writes it as the file the app reads.

    python3 train.py examples.bin eye.bin [--epochs 10] [--hidden 48,24] [--without apps.txt] [--judge]

Only numpy is needed. For every example the net gives each thing on the page a score, and "none of them" always has the score 0.
--judge     first tells how good it is in apps it has never seen: four times it learns from three quarters of the apps
            and is asked about the rest. The same apps tell how much "90% sure" is worth, and that is put right in the file.
--without   leaves out these apps, to measure it honestly on real phones later.
"""
import argparse
import time

import numpy as np

WIDE = 113
# This number says that the thing is called something else today. The app never takes such a thing.
OTHER_NAME = 42
KINDS = ["same thing", "not on the page", "taken away", "nobody can tell", "other words"]
NOT_ON_THE_PAGE, TAKEN_AWAY, NOBODY_CAN_TELL = 1, 2, 3
# A wrong press is worse than a question, so what is gone counts this many times as much as what is still there.
GONE = 3
HEAD = 24


class Examples:
    def __init__(self, path):
        raw = np.fromfile(path, dtype=np.uint8)
        heads, spots, places, at = [], [], [], 0
        while at + HEAD <= len(raw):
            head = raw[at:at + HEAD].view(">i4").astype(int)
            a = at + HEAD
            b = a + 2 * head[5]
            at = b + head[5] * WIDE
            if at > len(raw):
                break
            heads.append(head)
            spots.append((a, b))
            places.append((b, at))
        self.heads = np.array(heads)
        self.app, self.kind, _, self.rule, self.right, self.count = self.heads.T
        # Small numbers in the file, as they take a quarter of the room. They become real ones when they are needed.
        self.x = np.concatenate([raw[a:b] for a, b in places]).view(np.int8).reshape(-1, WIDE)
        self.spot = np.concatenate([raw[a:b] for a, b in spots]).view(">i2").astype(np.int64)
        self.start = np.concatenate([[0], np.cumsum(self.count)])
        self.apps = open(path + ".apps", encoding="utf-8").read().split("\n")

    def __len__(self):
        return len(self.heads)

    def take(self, which):
        """Which rows belong to these examples, one after the other, and where each example begins."""
        start = np.concatenate([[0], np.cumsum(self.count[which])])
        return np.repeat(self.start[which] - start[:-1], self.count[which]) + np.arange(start[-1]), start

    def numbers(self, rows):
        return self.x[rows].astype(np.float32) / 127


class Net:
    def __init__(self, sizes, dice):
        self.weights = []
        for a, b in zip(sizes, sizes[1:]):
            self.weights += [dice.normal(0, np.sqrt(2 / a), (a, b)).astype(np.float32), np.zeros(b, np.float32)]

    def forward(self, x):
        layers, last = [x], len(self.weights) // 2 - 1
        for k in range(last + 1):
            z = layers[-1] @ self.weights[2 * k] + self.weights[2 * k + 1]
            layers.append(np.maximum(z, 0) if k < last else z)
        return layers

    def backward(self, layers, error):
        out, last = [None] * len(self.weights), len(self.weights) // 2 - 1
        for k in range(last, -1, -1):
            if k < last:
                error = error * (layers[k + 1] > 0)
            out[2 * k], out[2 * k + 1] = layers[k].T @ error, error.sum(0)
            error = error @ self.weights[2 * k].T
        return out


def save(net, calm, path):
    """How many layers, and for each of them its size, its weights and its bias. The scores of the last layer are made smaller by [calm]."""
    def whole(numbers):
        return np.array(numbers, ">i4").tobytes()

    with open(path, "wb") as f:
        f.write(whole([len(net.weights) // 2]))
        for k in range(0, len(net.weights), 2):
            by = calm if k + 2 == len(net.weights) else 1
            w, b = net.weights[k] / by, net.weights[k + 1] / by
            f.write(whole(w.shape) + w.astype(">f4").tobytes() + b.astype(">f4").tobytes())


def sure(scores, start):
    """How sure it is of every thing. What is missing to 1 is "none of them"."""
    count = np.diff(start)
    top = np.maximum(np.maximum.reduceat(scores, start[:-1]), 0)
    e = np.exp(scores - np.repeat(top, count))
    return e / np.repeat(np.add.reduceat(e, start[:-1]) + np.exp(-top), count)


def train(examples, which, epochs, hidden, seed, batch=128, rate=2e-3):
    dice = np.random.default_rng(seed)
    net = Net((WIDE, *hidden, 1), dice)
    slow = [np.zeros_like(w) for w in net.weights]
    size = [np.zeros_like(w) for w in net.weights]
    steps, t = epochs * (len(which) // batch), 0
    worth = np.where(np.isin(examples.kind, (NOT_ON_THE_PAGE, TAKEN_AWAY)), GONE, 1)
    for _ in range(epochs):
        order = dice.permutation(which)
        for b in range(0, len(order) - batch + 1, batch):
            now = order[b:b + batch]
            rows, start = examples.take(now)
            layers = net.forward(examples.numbers(rows))
            p, count = sure(layers[-1][:, 0], start), np.diff(start)
            # The frame of a button and the word on it are the same answer, so the net may share it out between them.
            right = is_right(examples, rows, start, now)
            share = np.repeat(np.maximum(np.add.reduceat(p * right, start[:-1]), 1e-9), count)
            error = np.repeat(worth[now], count) * (p - np.where(right, p / share, 0)) / batch
            slopes = net.backward(layers, error[:, None].astype(np.float32))
            t += 1
            step = rate * 0.5 * (1 + np.cos(np.pi * t / steps)) + 1e-5
            for k, (w, g) in enumerate(zip(net.weights, slopes)):
                if k % 2 == 0:
                    g = g + 1e-5 * w
                slow[k] = 0.9 * slow[k] + 0.1 * g
                size[k] = 0.999 * size[k] + 0.001 * g * g
                w -= step * (slow[k] / (1 - 0.9 ** t)) / (np.sqrt(size[k] / (1 - 0.999 ** t)) + 1e-8)
    return net


def is_right(examples, rows, start, which):
    there, right = examples.right[which] >= 0, np.maximum(examples.right[which], 0)
    spot = np.where(there, examples.spot[rows][start[:-1] + right], -1)
    return examples.spot[rows] == np.repeat(spot, np.diff(start))


def scores(net, examples, which, at_once=4000):
    parts = [which[a:a + at_once] for a in range(0, len(which), at_once)]
    return np.concatenate([net.forward(examples.numbers(examples.take(part)[0]))[-1][:, 0] for part in parts])


def answer(raw, examples, which, calm=1.0):
    """How sure the net is of its best answer, and if that is right. The same way as Eye.kt does it in the app."""
    rows, start = examples.take(which)
    p = sure(raw / calm, start)
    one = np.repeat(np.arange(len(which)), np.diff(start)) * 1000 + examples.spot[rows]
    _, same = np.unique(one, return_inverse=True)
    together = np.bincount(same, p)[same]
    best = np.lexsort((p, together, one // 1000))[start[1:] - 1]
    other = examples.x[rows[best], OTHER_NAME] > 0
    return np.where(other, 0, together[best]), is_right(examples, rows, start, which)[best]


def calmer(raw, examples, which):
    """The net is asked about apps it doesn't know, and there it may be more sure than it should be. By how much?"""
    def surprise(calm):
        how_sure, right = answer(raw, examples, which, calm)
        asked = how_sure > 0
        p = np.clip(how_sure[asked], 1e-4, 1 - 1e-4)
        return -np.where(right[asked], np.log(p), np.log(1 - p)).mean()

    return min(np.arange(0.6, 2.01, 0.05), key=surprise)


def tell(name, examples, which, how_sure, right):
    there = (examples.right[which] >= 0).sum()
    print(f"{name}: {len(which)} examples, in {there} of them it is there")
    for limit in (0.5, 0.8, 0.9, 0.93, 0.95, 0.97, 0.99):
        says = how_sure[which] >= limit
        good, bad = (says & right[which]).sum(), (says & ~right[which]).sum()
        print(f"   at least {limit} sure: finds {good / max(there, 1):.1%}, wrong {bad / len(which):.2%}")


def judge(examples, learnable, epochs, hidden):
    dice = np.random.default_rng(5)
    apps = np.unique(examples.app)
    fold = dict(zip(dice.permutation(apps), np.arange(len(apps)) % 4))
    part = np.array([fold[a] for a in examples.app])
    raws, asked = [], []
    for k in range(4):
        which = np.where((part != k) & learnable)[0]
        asked.append(np.where((part == k) & learnable)[0])
        raws.append(scores(train(examples, which, epochs, hidden, seed=k), examples, asked[-1]))
    hard = [a[examples.rule[a] == -2] for a in asked]
    # The doubt of one quarter is measured with the other three, so that nothing here knows its own answer.
    how_sure, right = np.zeros(len(examples)), np.zeros(len(examples), bool)
    calms = []
    for raw, a in zip(raws, asked):
        calms.append(calmer(raw, examples, a))
    for k, (raw, a) in enumerate(zip(raws, asked)):
        how_sure[a], right[a] = answer(raw, examples, a, np.mean(calms[:k] + calms[k + 1:]))
    every, hard = np.concatenate(asked), np.concatenate(hard)
    tell("Apps it has never seen", examples, every, how_sure, right)
    tell("Where the rules don't know", examples, hard, how_sure, right)
    for k, name in enumerate(KINDS):
        if (examples.kind[every] == k).any():
            tell(name.capitalize(), examples, every[examples.kind[every] == k], how_sure, right)
    print("What it says and how often that is true, where the rules don't know:")
    for low, high in ((0.3, 0.5), (0.5, 0.7), (0.7, 0.8), (0.8, 0.9), (0.9, 0.95), (0.95, 0.99), (0.99, 1.01)):
        says = hard[(how_sure[hard] >= low) & (how_sure[hard] < high)]
        if len(says):
            print(f"   {how_sure[says].mean():.1%} sure: {right[says].mean():.1%} right, {len(says)} times")
    print(f"calmer by {np.mean(calms):.2f} ({', '.join(f'{c:.2f}' for c in calms)})")
    return float(np.mean(calms))


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("examples")
    a.add_argument("out")
    a.add_argument("--epochs", type=int, default=10)
    a.add_argument("--hidden", default="48,24")
    a.add_argument("--calm", type=float, default=1.0, help="what --judge found out, when it doesn't run again")
    a.add_argument("--without")
    a.add_argument("--judge", action="store_true")
    args = a.parse_args()
    begin, examples, calm = time.time(), Examples(args.examples), args.calm
    hidden = tuple(int(x) for x in args.hidden.split(","))
    learnable = examples.kind != NOBODY_CAN_TELL
    print(f"{len(examples)} examples from {len(examples.apps)} apps")
    if args.judge:
        calm = judge(examples, learnable, args.epochs, hidden)
    if args.without:
        left_out = set(open(args.without, encoding="utf-8").read().split())
        learnable &= np.array([examples.apps[k] not in left_out for k in examples.app])
    which = np.where(learnable)[0]
    save(train(examples, which, args.epochs, hidden, seed=9), calm, args.out)
    print(f"{args.out} written, {time.time() - begin:.0f} seconds")


if __name__ == "__main__":
    main()
