package simbiotics.plugs.interfaces;

import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;

import java.io.BufferedReader;
import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public interface iDecoder {
    PopulationEncoding decode(BufferedReader reader, ImageRenderer renderer) throws IOException;
}
