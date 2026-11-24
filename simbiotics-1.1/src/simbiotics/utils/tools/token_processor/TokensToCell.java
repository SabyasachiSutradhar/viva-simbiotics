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

import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.plugs.interfaces.iEncoding;

/**
 Created by jonny on 10/06/16. */
public class TokensToCell implements iTokenProcessor {

    public iEncoding parse(String[] tokens){
        String cell_type = tokens[0];
        double x = Double.parseDouble(tokens[1]);
        double y = Double.parseDouble(tokens[2]);
        double z = Double.parseDouble(tokens[3]);

        iEncoding encoding = new CellEncoding();
        encoding.addData("cell_type", cell_type);
        encoding.addData("position", new double[]{x, y, z});
        return encoding;
    }
}
