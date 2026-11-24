package simbiotics.library.models.dna_hydrogel.util;

import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.plugs.interfaces.iDecoder;
import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.io.BufferedReader;
import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public class DNAConnectivityDecoder implements iDecoder {

    public PopulationEncoding decode(BufferedReader reader, ImageRenderer renderer) throws IOException {

        PopulationEncoding population_encoding = new PopulationEncoding();

        reader.readLine();
        String line = reader.readLine();
        String[] tokens;

        while(line != null){
            tokens = line.split(",");

            // parse tokens into cell instance
            iEncoding instance = (iEncoding)renderer.parsers.get("token_parser").parse(tokens);

            // filter out certain cells using the cell parser
            if(renderer.filterCellData(instance)){

                // for all filtered cells, apply other parsers
                if(renderer.modifiers != null)
                    for(iProcessor modifier : renderer.modifiers)
                        modifier.parse(instance);

                // add the instance to the population
                population_encoding.addInstance(instance);
            }

            line = reader.readLine();
        }
        return population_encoding;
    }
}
