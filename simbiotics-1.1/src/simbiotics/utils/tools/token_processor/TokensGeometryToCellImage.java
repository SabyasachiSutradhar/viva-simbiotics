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
public class TokensGeometryToCellImage implements iProcessor<iEncoding, String[]> {
    public iEncoding parse(String[] tokens){
        CellEncoding cell_data = new CellEncoding();
        try{
            cell_data.addData("geometry_type", tokens[0]);
            cell_data.addData("geometry_id", tokens[1]);
            cell_data.addData("agent_type", tokens[2]);
            cell_data.addData("agent_id", tokens[3]);
            cell_data.addData("cell_type", tokens[4]);
            cell_data.addData("body_type", tokens[5]);
            cell_data.addData("body_class", tokens[6]);
            cell_data.addData("position", new double[]{Double.valueOf(tokens[7]), Double.valueOf(tokens[8]), Double.valueOf(tokens[9])});
            cell_data.addData("radius", Double.valueOf(tokens[10]));
            cell_data.addData("colour", new Color(Integer.valueOf(tokens[11]), Integer.valueOf(tokens[12]), Integer.valueOf(tokens[13]), Integer.valueOf(tokens[14])));
            cell_data.addData("pressure", tokens[15]);
            cell_data.addData("neighbours", tokens[16]);
            cell_data.addData("mass", tokens[17]);
            cell_data.addData("bonds", tokens[18]);

        }catch(Exception e){
           // System.out.println("TokensGeometryToCellImage.parse() : Warning - one of the cell properties the renderer tried to load is not present in the encoding.");
        }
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
