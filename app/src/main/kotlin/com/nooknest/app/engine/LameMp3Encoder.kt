package com.nooknest.app.engine

import de.sciss.jump3r.mp3.BRHist
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Parse
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib

/**
 * Thin wrapper around the pure-Java LAME port (jump3r) that avoids the javax.sound
 * dependent high level API, so it runs fine on Android.
 *
 * Samples are passed as 32-bit signed ints (16-bit PCM shifted left by 16).
 */
class LameMp3Encoder(sampleRate: Int, private val channels: Int, bitrateKbps: Int, quality: Int = 7) {
  private val lame = Lame()
  private val gfp: LameGlobalFlags

  init {
    val gaud = GetAudio()
    val ga = GainAnalysis()
    val bs = BitStream()
    val p = Presets()
    val qupvt = QuantizePVT()
    val qu = Quantize()
    val vbr = VBRTag()
    val ver = Version()
    val id3 = ID3Tag()
    val rv = Reservoir()
    val tak = Takehiro()
    val parse = Parse()
    @Suppress("UNUSED_VARIABLE") val hist = BRHist()
    val mpg = MPGLib()
    val intf = Interface()
    val common = Common()
    lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
    bs.setModules(ga, mpg, ver, vbr)
    id3.setModules(bs, ver)
    p.setModules(lame)
    qu.setModules(bs, rv, qupvt, tak)
    qupvt.setModules(tak, rv, lame.enc.psy)
    rv.setModules(bs)
    tak.setModules(qupvt)
    vbr.setModules(lame, bs, ver)
    gaud.setModules(parse, mpg)
    parse.setModules(ver, id3, p)
    mpg.setModules(intf, common)
    intf.setModules(vbr, common)

    gfp = lame.lame_init()
    gfp.num_channels = channels
    gfp.in_samplerate = sampleRate
    gfp.mode = if (channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
    gfp.brate = bitrateKbps
    gfp.quality = quality
    id3.id3tag_init(gfp)
    gfp.write_id3tag_automatic = false
    gfp.findReplayGain = false
    gfp.bWriteVbrTag = false
    val rc = lame.lame_init_params(gfp)
    require(rc >= 0) { "LAME init failed ($rc)" }
  }

  private var out = ByteArray(16 * 1024)

  /** Encodes [frames] samples per channel and returns a view of the produced bytes. */
  fun encode(left: IntArray, right: IntArray, frames: Int): Pair<ByteArray, Int> {
    val needed = (1.25 * frames).toInt() + 7200
    if (out.size < needed) out = ByteArray(needed)
    val r = if (channels == 1) left else right
    val n = lame.lame_encode_buffer_int(gfp, left, r, frames, out, 0, out.size)
    require(n >= 0) { "LAME encode error ($n)" }
    return out to n
  }

  fun flush(): Pair<ByteArray, Int> {
    if (out.size < 7200) out = ByteArray(7200)
    val n = lame.lame_encode_flush(gfp, out, 0, out.size)
    return out to maxOf(n, 0)
  }

  fun close() {
    runCatching { lame.lame_close(gfp) }
  }
}
