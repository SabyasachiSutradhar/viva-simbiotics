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

import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.utils.tools.model_encoding.Encoding;
import simbiotics.plugs.interfaces.iEncoding;

/**
 Created by jonny on 10/06/16. */
public class DNATokenProcessor implements iProcessor<iEncoding, String[]> {
    public iEncoding parse(String[] tokens){
        iEncoding encoding = new Encoding();
        encoding.addData("position", new double[]{Double.valueOf(tokens[0]), Double.valueOf(tokens[1]), Double.valueOf(tokens[2])});
        encoding.addData("connected_to", new double[]{Double.valueOf(tokens[3]), Double.valueOf(tokens[4]), Double.valueOf(tokens[5])});
        return encoding;
    }
}
