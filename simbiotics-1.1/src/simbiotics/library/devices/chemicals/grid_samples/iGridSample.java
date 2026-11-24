package simbiotics.library.devices.chemicals.grid_samples;

import simbiotics.library.devices.chemicals.qGridCapturer;
import simbiotics.utils.tools.model_encoding.Encoding;

/**
 * Created by jonny on 02/09/17.
 */
public interface iGridSample<T> {

    T takeSample(Encoding encoding);
    void encodeImage(Encoding encoding);
}
