"""Trains the small net that recognises a button again, and writes it as the file the app reads.

    python3 train.py examples.bin eye.bin [--epochs 6] [--hidden 48,24] [--without apps.txt] [--judge]

Only numpy is needed. For every example the net gives each thing on the page a score, and "none of them" always has the score 0.
--judge     first tells how good it is in apps it has never seen: four times it learns from three quarters of the apps
            and is asked about the rest.
--without   leaves out these apps, to measure it honestly on real phones later.
"""
import argparse
import time

import numpy as np

WIDE = 61
KINDS = ["same thing", "not on the page", "taken away", "nobody can tell", "other words"]
NOBODY_CAN_TELL = 3


class Examples:
    def __init__(self, path):
        raw = np.fromfile(path, dtype=np.uint8)
        heads, places, at = [], [], 0
        while at + 20 <= len(raw):
            head = raw[at:at + 20].view(">i4").astype(int)
            at += 20
            size = head[2] * WIDE
            if at + size > len(raw):
                break
            heads.append(head)
            places.append((at, at + size))
            at += size
        self.heads = np.array(heads)
        self.x = np.concatenate([raw[a:b] for a, b in places]).view(np.int8).reshape(-1, WIDE).astype(np.float32) / 127
        self.start = np.concatenate([[0], np.cumsum(self.heads[:, 2])])
        self.app, self.kind, _, self.right, self.rule = self.heads.T
        self.apps = open(path + ".apps", encoding="utf-8").read().split("\n")

    def __len__(self):
        return len(self.heads)

    def take(self, which):
        """The rows of these examples one after the other, and where each example begins."""
        rows = np.concatenate([np.arange(self.start[i], self.start[i + 1]) for i in which])
        return self.x[rows], np.concatenate([[0], np.cumsum(self.heads[which, 2])])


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

    def save(self, path):
        with open(path, "wb") as f:
            f.write(np.array([len(self.weights) // 2], ">i4").tobytes())
            for w, b in zip(self.weights[::2], self.weights[1::2]):
                f.write(np.array(w.shape, ">i4").tobytes() + w.astype(">f4").tobytes() + b.astype(">f4").tobytes())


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
    for _ in range(epochs):
        order = dice.permutation(which)
        for b in range(0, len(order) - batch + 1, batch):
            now = order[b:b + batch]
            x, start = examples.take(now)
            layers = net.forward(x)
            p = sure(layers[-1][:, 0], start)
            wanted, right = np.zeros_like(p), examples.right[now]
            wanted[start[:-1][right >= 0] + right[right >= 0]] = 1
            slopes = net.backward(layers, ((p - wanted) / batch)[:, None].astype(np.float32))
            t += 1
            step = rate * 0.5 * (1 + np.cos(np.pi * t / steps)) + 1e-5
            for k, (w, g) in enumerate(zip(net.weights, slopes)):
                if k % 2 == 0:
                    g = g + 1e-5 * w
                slow[k] = 0.9 * slow[k] + 0.1 * g
                size[k] = 0.999 * size[k] + 0.001 * g * g
                w -= step * (slow[k] / (1 - 0.9 ** t)) / (np.sqrt(size[k] / (1 - 0.999 ** t)) + 1e-8)
    return net


def answer(net, examples, which):
    x, start = examples.take(which)
    p = sure(net.forward(x)[-1][:, 0], start)
    best = np.array([p[a:b].argmax() for a, b in zip(start, start[1:])])
    return best, p[start[:-1] + best]


def tell(name, examples, which, best, how_sure):
    right, there = examples.right[which], (examples.right[which] >= 0).sum()
    print(f"{name}: {len(which)} examples, in {there} of them it is there")
    for limit in (0.5, 0.8, 0.9, 0.95, 0.99):
        says = how_sure[which] >= limit
        good, bad = (says & (best[which] == right)).sum(), (says & (best[which] != right)).sum()
        print(f"   at least {limit} sure: finds {good / max(there, 1):.1%}, wrong {bad / len(which):.2%}")


def judge(examples, learnable, epochs, hidden):
    dice = np.random.default_rng(5)
    apps = np.unique(examples.app)
    fold = dict(zip(dice.permutation(apps), np.arange(len(apps)) % 4))
    part = np.array([fold[a] for a in examples.app])
    best, how_sure = np.zeros(len(examples), int), np.zeros(len(examples))
    for k in range(4):
        net = train(examples, np.where((part != k) & learnable)[0], epochs, hidden, seed=k)
        asked = np.where(part == k)[0]
        best[asked], how_sure[asked] = answer(net, examples, asked)
    every = np.arange(len(examples))
    tell("Apps it has never seen", examples, every, best, how_sure)
    tell("Where the rules don't know", examples, every[examples.rule == -2], best, how_sure)
    for k, name in enumerate(KINDS):
        if (examples.kind == k).any():
            tell(name.capitalize(), examples, every[examples.kind == k], best, how_sure)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("examples")
    a.add_argument("out")
    a.add_argument("--epochs", type=int, default=6)
    a.add_argument("--hidden", default="48,24")
    a.add_argument("--without")
    a.add_argument("--judge", action="store_true")
    args = a.parse_args()
    begin, examples = time.time(), Examples(args.examples)
    hidden = tuple(int(x) for x in args.hidden.split(","))
    learnable = examples.kind != NOBODY_CAN_TELL
    print(f"{len(examples)} examples from {len(examples.apps)} apps")
    if args.judge:
        judge(examples, learnable, args.epochs, hidden)
    if args.without:
        left_out = set(open(args.without, encoding="utf-8").read().split())
        learnable &= np.array([examples.apps[k] not in left_out for k in examples.app])
    train(examples, np.where(learnable)[0], args.epochs, hidden, seed=9).save(args.out)
    print(f"{args.out} written, {time.time() - begin:.0f} seconds")


if __name__ == "__main__":
    main()
