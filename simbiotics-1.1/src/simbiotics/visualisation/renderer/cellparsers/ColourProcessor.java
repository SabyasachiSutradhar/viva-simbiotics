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

package simbiotics.visualisation.renderer.cellparsers;

import simbiotics.utils.tools.model_encoding.CellEncoding;

import java.awt.*;

/**
 * Created by jonny on 31/05/16.
 */
public class ColourProcessor implements iProcessor<Boolean, CellEncoding> {
    private Color colour;

    public ColourProcessor(Color colour){
        this.colour = colour;
    }

    public Boolean parse(CellEncoding cell_data){
        return cell_data.getData("colour").equals(colour);
    }
}
