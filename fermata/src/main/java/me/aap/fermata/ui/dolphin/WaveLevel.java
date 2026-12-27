package me.aap.fermata.ui.dolphin;

import android.media.audiofx.Visualizer;

import me.aap.utils.log.Log;

/**
 * Çalan sesin anlık seviyesini (0..1) okur ve dalgalara verir. Android'in {@link Visualizer}'ını
 * kullanır; bunun için RECORD_AUDIO izni gerekir. İzin yoksa/başarısız olursa sessizce kapanır ve
 * dalgalar yalnızca hafif boşta hareketini sürdürür.
 */
class WaveLevel {
	private Visualizer vis;

	interface Sink {
		void onLevel(float level);
	}

	boolean start(Sink sink) {
		try {
			vis = new Visualizer(0); // 0 = genel çıkış karışımı (RECORD_AUDIO ister)
			vis.setCaptureSize(Visualizer.getCaptureSizeRange()[0]);
			vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
				@Override
				public void onWaveFormDataCapture(Visualizer v, byte[] wf, int rate) {
					if (wf == null || wf.length == 0) return;
					long sum = 0;
					for (byte b : wf) {
						int a = (b & 0xFF) - 128;
						sum += (long) a * a;
					}
					double rms = Math.sqrt(sum / (double) wf.length) / 128.0;
					sink.onLevel((float) Math.min(1.0, rms * 2.5));
				}

				@Override
				public void onFftDataCapture(Visualizer v, byte[] fft, int rate) {
				}
			}, Visualizer.getMaxCaptureRate() / 2, true, false);
			vis.setEnabled(true);
			return true;
		} catch (Throwable err) {
			Log.w(err, "Visualizer kullanılamıyor (RECORD_AUDIO izni yok olabilir)");
			release();
			return false;
		}
	}

	void release() {
		if (vis != null) {
			try {
				vis.setEnabled(false);
				vis.release();
			} catch (Throwable ignore) {
			}
			vis = null;
		}
	}
}
