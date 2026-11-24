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

import java.awt.*;

/**
 Created by jonny on 10/06/16. */
public class GeometryTokensToCell implements iTokenProcessor {

    int n;
    String[] tokens;

    public iEncoding parse(String[] tokens){
        n = 0;
        this.tokens = tokens;

        String geometry_type = nextToken();
        long geometry_id = Long.parseLong(nextToken());
        String agent_type = nextToken();
        int agent_id = Integer.parseInt(nextToken());
        String cell_type = nextToken();
        String body_type = nextToken();
        String body_class = nextToken();
        double x = Double.parseDouble(nextToken());
        double y = Double.parseDouble(nextToken());
        double z = Double.parseDouble(nextToken());
        double radius = Double.parseDouble(nextToken());
        int r = Integer.parseInt(nextToken());
        int g = Integer.parseInt(nextToken());
        int b = Integer.parseInt(nextToken());
        int a = Integer.parseInt(nextToken());
        double pressure = Double.parseDouble(nextToken());
        int neighbours = Integer.parseInt(nextToken());
        double mass = Double.parseDouble(nextToken());
        int bonds = Integer.parseInt(nextToken());

        CellEncoding encoding = new CellEncoding();
        encoding.addData("geometry_type", geometry_type);
        encoding.addData("geometry_id", geometry_id);
        encoding.addData("agent_type", agent_type);
        encoding.addData("agent_id", agent_id);
        encoding.addData("cell_type", cell_type);
        encoding.addData("body_type", body_type);
        encoding.addData("body_class", body_class);
        encoding.addData("position", new double[]{x, y, z});
        encoding.addData("radius", radius);
        encoding.addData("colour", new Color(r, g, b, a));
        encoding.addData("pressure", pressure);
        encoding.addData("neighbours", neighbours);
        encoding.addData("mass", mass);
        encoding.addData("bonds", bonds);
        return encoding;
    }

    public String nextToken(){
        return tokens[n++];
    }
}
