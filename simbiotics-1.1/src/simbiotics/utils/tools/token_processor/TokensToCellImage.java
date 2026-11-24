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

package simbiotics.utils.tools.token_processor;

import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;

/**
 Created by jonny on 10/06/16. */
public class TokensToCellImage implements iProcessor<iEncoding, String[]> {
    public iEncoding parse(String[] tokens){
        CellEncoding cell_data = new CellEncoding();
        cell_data.addData("agent_type", tokens[0]);
        cell_data.addData("cell_type", tokens[1]);
        cell_data.addData("position", new double[]{Double.valueOf(tokens[2]), Double.valueOf(tokens[3]), Double.valueOf(tokens[4])});
        cell_data.addData("radius", Double.valueOf(tokens[5]));
        cell_data.addData("colour", new Color(Integer.valueOf(tokens[6]), Integer.valueOf(tokens[7]), Integer.valueOf(tokens[8]), Integer.valueOf(tokens[9])));
        return cell_data;
    }

    public void OLD(){

        //cell_data.cell_type = tokens[1];
        //cell_data.position = new double[]{Double.valueOf(tokens[2]), Double.valueOf(tokens[3]), Double.valueOf(tokens[4])};
        //cell_data.radius = Double.valueOf(tokens[5]);
        //cell_data.colour = new Color(Integer.valueOf(tokens[6]), Integer.valueOf(tokens[7]), Integer.valueOf(tokens[8]), Integer.valueOf(tokens[9]));
        //double CV = 0.5;
        //cell_data.radius *= (1 - CV/2) + Math.random() * CV;
    }
}
