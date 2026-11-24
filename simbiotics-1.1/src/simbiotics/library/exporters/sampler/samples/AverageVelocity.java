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

package simbiotics.library.exporters.sampler.samples;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/17.
 */

public class AverageVelocity extends Sample {


    public AverageVelocity(){}

    public double takeSample(){
        double total_velocity = 0;

        ArrayList<iAgent> cells = new ArrayList(World.getInstance().getCellList());
        for(iAgent cell : cells)
            total_velocity += Matrix.norm(cell.getBody().getVelocity());
        total_velocity /= cells.size();

        return total_velocity;

    }

    public String getID(){
        return "velocity";
    }
}