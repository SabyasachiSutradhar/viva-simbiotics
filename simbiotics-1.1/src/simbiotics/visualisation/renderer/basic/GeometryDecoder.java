package simbiotics.visualisation.renderer.basic;

import simbiotics.plugs.interfaces.iDecoder;
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;

import java.io.BufferedReader;
import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public class GeometryDecoder implements iDecoder {

    public PopulationEncoding decode(BufferedReader reader, ImageRenderer renderer) throws IOException {

        PopulationEncoding population_encoding = new PopulationEncoding();

        // read in world min [skip first line ("world min:")]
        reader.readLine();
        String line = reader.readLine();
        String[] tokens = line.split(",");
        renderer.world_min = new double[]{Double.parseDouble(tokens[0]), Double.parseDouble(tokens[1]), Double.parseDouble(tokens[2])};

        // read in world max [skip first line ("world max:")]
        reader.readLine();
        line = reader.readLine();
        tokens = line.split(",");
        renderer.world_max = new double[]{Double.parseDouble(tokens[0]), Double.parseDouble(tokens[1]), Double.parseDouble(tokens[2])};

        reader.readLine();
        reader.readLine();
        line = reader.readLine();

        while(line != null){
            tokens = line.split(",");

            // parse tokens into cell instance
            CellEncoding instance = (CellEncoding)renderer.parsers.get("token_parser").parse(tokens);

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
