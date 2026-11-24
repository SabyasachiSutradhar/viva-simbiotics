package simbiotics.library.devices.chemicals.grid_samples;

import simbiotics.utils.tools.model_encoding.Encoding;

/**
 * Created by jonny on 02/09/17.
 */
public interface iGridSampleOld<T> {
    T takeSample(Encoding criteria);
    String getName();
}
