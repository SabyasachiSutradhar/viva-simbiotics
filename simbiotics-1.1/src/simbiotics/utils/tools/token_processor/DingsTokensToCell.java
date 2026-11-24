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
public class DingsTokensToCell implements iTokenProcessor {

    private String species;

    public DingsTokensToCell(String species){
        this.species = species;
    }

    public iEncoding parse(String[] tokens){
        double diameter = Double.parseDouble(removeDecimal(tokens[6]));
        double x = Double.parseDouble(removeDecimal(tokens[12]));
        double y = Double.parseDouble(removeDecimal(tokens[13]));
        double z = 46;
        CellEncoding cell_encoding = new CellEncoding();
        cell_encoding.addData("species", species);
        cell_encoding.addData("diameter", diameter);
        cell_encoding.addData("position", new double[]{x, y, z});
        return cell_encoding;
    }

    public String removeDecimal(String input){
        String[] tokens = input.split("\\.");
        tokens[1] = tokens[1].trim();
        char[] raw = tokens[1].toCharArray();
        String output = tokens[0] + "." + raw[0] + "" + (raw.length > 2 ? raw[2] : 0);
        return output;
    }
}
