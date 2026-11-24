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

package simbiotics.library.models.dna_hydrogel.util;

import cx3dp.gui.Vector3d;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;
import java.util.ArrayList;

public class DNAConnectivityDrawer extends Drawer {

    /** Constructor **/
    public DNAConnectivityDrawer(){
        super();
    }

    /** Draw all the cells of the defined type **/
    public void draw(Graphics g){
        Color c = g.getColor();
        try{
            ArrayList<iEncoding> encoding = ImageRenderer.population_encoding.getCastedInstances();

            for(int i = 0; i < encoding.size(); i++){
                iEncoding encoded_connection = encoding.get(i);
                if(encoded_connection == null)
                    continue;
                drawConnection(encoded_connection);
            }
        }catch(Exception e){
            e.printStackTrace();
            System.out.println("EncodingBacteriaDrawer: error! could not draw a cell instance");
        }
        g.setColor(c);
    }

    /** Draw an individual cell **/
    public void drawConnection(iEncoding connection){
        drawLine(new Vector3d(connection.<double[]> getData("position")), new Vector3d(connection.<double[]> getData("connected_to")));
    }
}
