#!/usr/bin/env python3
"""Generate an original, royalty-free synthesized score and story sound pack."""
import math, os, random, struct, subprocess, tempfile, wave
from pathlib import Path

ROOT = Path("app/src/main/res/raw")
ROOT.mkdir(parents=True, exist_ok=True)
SR = 22050
random.seed(14112021)

def midi(n): return 440.0 * (2.0 ** ((n - 69) / 12.0))

def render(name, seconds, sample_fn, bitrate="96k"):
    count = int(SR * seconds)
    wav_path = ROOT / (name + ".wav")
    mp3_path = ROOT / (name + ".mp3")
    with wave.open(str(wav_path), "wb") as wf:
        wf.setnchannels(1); wf.setsampwidth(2); wf.setframerate(SR)
        block = bytearray()
        for i in range(count):
            t = i / SR
            v = max(-0.98, min(0.98, sample_fn(t, i, seconds)))
            block.extend(struct.pack("<h", int(v * 32767)))
            if len(block) >= 65536:
                wf.writeframesraw(block); block.clear()
        if block: wf.writeframesraw(block)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path),
                    "-codec:a", "libmp3lame", "-b:a", bitrate, str(mp3_path)], check=True)
    wav_path.unlink()

def piano(freq, age):
    if age < 0: return 0.0
    env = math.exp(-age * 2.8) * min(1.0, age * 35.0)
    return env * (math.sin(2*math.pi*freq*age) +
                  .32*math.sin(2*math.pi*freq*2.01*age) +
                  .12*math.sin(2*math.pi*freq*3.98*age))

def score(chapter):
    bpm = 66.0
    beat = 60.0 / bpm
    # A warm D/F-major palette, with a recurring two-note "sighting" motif.
    progressions = [
        [(50,57,62,66),(45,52,57,61),(47,54,59,62),(43,50,55,59)],
        [(50,57,62,66),(48,55,60,64),(45,52,57,61),(43,50,55,59)],
        [(50,57,62,66),(45,52,57,61),(41,48,53,57),(43,50,55,59)],
        [(45,52,57,61),(47,54,59,62),(50,57,62,66),(43,50,55,59)],
        [(50,57,62,66),(45,52,57,61),(43,50,55,59),(50,57,62,66)],
        [(50,57,62,66),(48,55,60,64),(45,52,57,61),(50,57,62,66)],
        [(50,57,62,66),(45,52,57,61),(43,50,55,59),(50,57,62,66)]
    ][chapter-1]
    motif = [74, 78, 81, 78, 76, 74]
    def sample(t, idx, total):
        bar = int(t / (beat*4))
        within = t % (beat*4)
        chord = progressions[bar % len(progressions)]
        val = 0.0
        # Soft piano arpeggio, felt-like attack and natural decay.
        step = beat * (0.5 if chapter >= 3 else 1.0)
        note_index = int(within / step)
        note_age = within - note_index * step
        note = chord[(note_index + (bar % 2)) % 4] + (12 if chapter in (3,6,7) and note_index % 3 == 2 else 0)
        val += .18 * piano(midi(note), note_age)
        # Low cello-like bowed foundation enters after the opening chapter.
        if chapter >= 3:
            f = midi(chord[0]-12)
            val += .055 * (math.sin(2*math.pi*f*t) + .28*math.sin(4*math.pi*f*t)) * min(1,t*1.4)
        if chapter >= 4:
            f2 = midi(chord[2])
            val += .022 * math.sin(2*math.pi*f2*t) * (0.7 + .3*math.sin(2*math.pi*.12*t))
        # Celesta pinpoints in chapters 5 and 7.
        if chapter in (5,7):
            cel_step = beat*2
            age = t % cel_step
            cel_note = chord[(bar+1)%4] + 24
            val += .045 * piano(midi(cel_note), age)
        # Two-note motif: unresolved early, upward resolution in the final chapters.
        motif_period = beat*8
        pos = t % motif_period
        if pos < beat*.9:
            val += .085 * piano(midi(74), pos)
        elif beat*1.25 < pos < beat*2.15:
            second = 78 if chapter < 6 else 81
            val += .08 * piano(midi(second), pos-beat*1.25)
        fade = min(1.0, t/1.5, max(0.0,(total-t)/2.5))
        return val * fade
    return sample

for ch in range(1,8):
    render(f"story_music_ch{ch:02d}", 40.0, score(ch), "96k")

def rain(t, i, total):
    n = random.uniform(-1,1)
    # Gentle filtered rain bed with occasional distant low thunder swell.
    smooth = (math.sin(2*math.pi*17*t)*.10 + math.sin(2*math.pi*29*t)*.06)
    thunder = .16 * math.exp(-((t-7.0)/2.1)**2) + .09 * math.exp(-((t-17.0)/3.0)**2)
    fade = min(1.0,t/1.5,max(0.0,(total-t)/1.5))
    return (n*.12 + smooth + thunder*math.sin(2*math.pi*42*t))*fade

def soft_wind(t,i,total):
    n=random.uniform(-1,1)
    swell=.08*(.5+.5*math.sin(2*math.pi*t/8))
    return n*swell

def room(t,i,total):
    return random.uniform(-1,1)*.018 + .012*math.sin(2*math.pi*53*t)

ambiences=[rain,rain,room,soft_wind,room,soft_wind,room]
for ch,fn in enumerate(ambiences,1):
    render(f"story_ambience_ch{ch:02d}", 12.0, fn, "64k")

def effect(kind):
    def fn(t,i,total):
        if kind=="page":
            return random.uniform(-1,1)*.18*math.exp(-t*18)*math.sin(math.pi*min(1,t/.16))
        if kind=="wood":
            return (.5*math.sin(2*math.pi*145*t)+.2*math.sin(2*math.pi*310*t))*math.exp(-t*24)
        if kind=="tick":
            return .5*math.sin(2*math.pi*1100*t)*math.exp(-t*65)
        if kind=="slide":
            f=480-260*min(1,t/.55)
            return .12*math.sin(2*math.pi*f*t)*math.exp(-t*3)
        if kind=="chime":
            return (.5*math.sin(2*math.pi*1046*t)+.3*math.sin(2*math.pi*1568*t)+.18*math.sin(2*math.pi*2093*t))*math.exp(-t*2.7)
        if kind=="exhale":
            return random.uniform(-1,1)*.10*math.exp(-t*3)
        if kind=="final":
            return (.55*math.sin(2*math.pi*392*t)+.25*math.sin(2*math.pi*587*t))*math.exp(-t*3)
        if kind=="honey":
            return (.5*math.sin(2*math.pi*1318*t)+.28*math.sin(2*math.pi*1976*t)+.15*math.sin(2*math.pi*2637*t))*math.exp(-t*2.1)
        return 0
    return fn

for name,kind,dur in [
    ("page_turn","page",.45),("wood_click","wood",.32),("clock_tick","tick",.22),
    ("queen_slide","slide",.7),("queen_capture_chime","chime",1.8),
    ("gentle_exhale","exhale",1.2),("final_piece","final",1.5),("honey_drop","honey",2.0)]:
    render("story_sfx_"+name,dur,effect(kind),"64k")

print("Generated 7 original chapter scores, 7 ambience loops and 8 sound effects.")
