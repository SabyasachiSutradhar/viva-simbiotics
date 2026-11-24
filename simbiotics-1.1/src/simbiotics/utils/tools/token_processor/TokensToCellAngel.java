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

import cx3dp.utilities.Matrix;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;

/**
 Created by jonny on 10/06/16. */
public class TokensToCellAngel implements iTokenProcessor {

    public iEncoding parse(String[] tokens){
        double area = Integer.parseInt(tokens[0]);
        double x = Double.parseDouble(tokens[1]);
        double z = Double.parseDouble(tokens[2]);
        double[] position = new double[]{x, 0.0, z};
        double length = Double.parseDouble(tokens[3]);
        double orientation = Double.parseDouble(tokens[4]);
        Color base_colour = new Color(82, 65, 100, 200);
        length /= 2;

        System.out.println(length);

        iEncoding encoding = new CellEncoding();
        encoding.addData("area", area);
        encoding.addData("position", position);
        encoding.addData("length", length);
        encoding.addData("orientation", orientation);
        encoding.addData("colour", ColourSchemeManager.mutateColour(base_colour, 5));

        double[] direction = new double[3];
        double orientation_in_radians = Math.toRadians(orientation);
        direction[0] = Math.cos(orientation_in_radians);
        direction[1] = 0;
        direction[2] = Math.sin(orientation_in_radians);

        double[] position_1 = Matrix.add(position, Matrix.scalarMult(length/2, direction));
        double[] position_2 = Matrix.add(position, Matrix.scalarMult(length/2, Maths.negativeMatrix(direction)));

        encoding.addData("position_1", position_1);
        encoding.addData("position_2", position_2);

        return encoding;
    }
}
