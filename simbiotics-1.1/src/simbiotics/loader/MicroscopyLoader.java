/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.loader;

import simbiotics.utils.maths.Maths;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;
import simbiotics.utils.tools.token_processor.TokensToCell;
import simbiotics.utils.tools.token_processor.iTokenProcessor;
import java.io.BufferedReader;
import java.io.FileReader;

/** Created by jonny on 10/06/16. */
public class MicroscopyLoader {
    public static iTokenProcessor token_processor;
    public static double[] image_size;
    public static double[] world_size;
    public static double[] shift = Maths.generateEmpty3DVector();
    public static int lines_to_skip;

    public static double x_scale;
    public static double y_scale;
    public static double z_scale;

    public static PopulationEncoding generatePopulation(String file, double[] image_size, double[] world_size){
        MicroscopyLoader.world_size = world_size;
        MicroscopyLoader.image_size = image_size;
        MicroscopyLoader.token_processor = new TokensToCell();
        MicroscopyLoader.lines_to_skip = 0;
        return generatePopulation(file);
    }
    public static PopulationEncoding generatePopulation(String file, double[] image_size, double[] world_size, iTokenProcessor token_processor){
        MicroscopyLoader.world_size = world_size;
        MicroscopyLoader.image_size = image_size;
        MicroscopyLoader.token_processor = token_processor;
        MicroscopyLoader.lines_to_skip = 0;
        return generatePopulation(file);
    }
    public static PopulationEncoding generatePopulation(String file, int lines_to_skip, double[] image_size, double[] world_size, iTokenProcessor token_processor){
        MicroscopyLoader.world_size = world_size;
        MicroscopyLoader.image_size = image_size;
        MicroscopyLoader.token_processor = token_processor;
        MicroscopyLoader.lines_to_skip = lines_to_skip;

        return generatePopulation(file);
    }
    public static PopulationEncoding generatePopulation(String file, int lines_to_skip, double[] image_size, double[] world_size, double[] shift, iTokenProcessor token_processor){
        MicroscopyLoader.world_size = world_size;
        MicroscopyLoader.image_size = image_size;
        MicroscopyLoader.token_processor = token_processor;
        MicroscopyLoader.lines_to_skip = lines_to_skip;
        MicroscopyLoader.shift = shift;

        return generatePopulation(file);
    }
    public static PopulationEncoding generatePopulation(String file) {
        PopulationEncoding population_encoding = new PopulationEncoding();
        String line = "";

        loadScales();

        try(BufferedReader reader = new BufferedReader(new FileReader(file))){

            for(int i = 0; i <= lines_to_skip; i++)
                line = reader.readLine();

            while(line != null){
                String[] tokens = line.split(",");
                iEncoding instance = token_processor.parse(tokens);
                correctPosition(instance);
                population_encoding.addInstance(instance);

                line = reader.readLine();
            }
        }catch(Exception e){
            e.printStackTrace();
        }

        return population_encoding;
    }

    public static void loadScales(){
        x_scale = (world_size[0]*2) / image_size[0];
        y_scale = (world_size[1]*2) / image_size[1];
        z_scale = (world_size[2]*2) / image_size[2];
    }

    public static void correctPosition(iEncoding instance){
        double[] position = null;
        if(instance.getData("position") != null){
            position = instance.getData("position");
            position = modifyPosition(position);
            instance.addData("position", position);
        }
        if(instance.getData("position_1") != null){
            position = instance.getData("position_1");
            position = modifyPosition(position);
            instance.addData("position_1", position);
        }
        if(instance.getData("position_2") != null){
            position = instance.getData("position_2");
            position = modifyPosition(position);
            instance.addData("position_2", position);
        }

        if(instance.getData("diameter") != null)
            instance.addData("diameter", (double)(instance.getData("diameter")) * Math.min(x_scale, Math.min(y_scale, z_scale)));
    }

    public static double[] modifyPosition(double[] position){
        position[0] *= x_scale;
        position[1] *= y_scale;
        position[2] *= z_scale;

        position[0] -= world_size[0];
        position[1] -= world_size[1];
        position[2] -= world_size[2];

        position[0] += shift[0];
        position[1] += shift[1];
        position[2] += shift[2];

        return position;
    }
}
