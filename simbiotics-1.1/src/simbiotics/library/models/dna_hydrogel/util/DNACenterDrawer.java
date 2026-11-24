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
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.behaviour.general.CellularProperties;

import java.awt.*;
import java.util.Collection;

public class DNACenterDrawer extends Drawer {


    public DNACenterDrawer(){
        super();
        this.drawer_id = "dna center";
    }

    @Override
    public void draw(Graphics g){
        Color c = g.getColor();
        g.setColor(Color.black);
        Collection<Geometry> geometries = World.getInstance().getGeometryList();

        for(Geometry geometry : geometries){
            g.setColor(Color.RED);


            iAgent cell = (iAgent) geometry.getAgent();
            CellularProperties property_holder = cell.getCellModuleCasted("property_holder");
            if(property_holder == null)
                continue;
            Geometry other_geometry = (Geometry) property_holder.getProperty("branch_id");
            iAgent other_cell = (iAgent) other_geometry.getAgent();
            double[] position = other_cell.getPosition();
            drawCircle(new Vector3d(position), geometry.getDiameter() / 4);

        }


        g.setColor(c);

    }
}
