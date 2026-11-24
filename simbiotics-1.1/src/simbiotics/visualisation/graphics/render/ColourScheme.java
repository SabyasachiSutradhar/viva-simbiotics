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

package simbiotics.visualisation.graphics.render;

import java.awt.*;

/**
 * Created by jonny on 27/11/15.
 */
public class ColourScheme {
    public String id;

    public Color
            background_colour,
            boundaries_colour,
            partition_colour,
            octree_colour,
            axis_colour,
            interaction_colour;

    public ColourScheme(String id, Color background_colour, Color boundaries_colour, Color partition_colour, Color octree_colour, Color axis_colour, Color interaction_colour){
        this.id = id;
        this.background_colour = background_colour;
        this.boundaries_colour = boundaries_colour;
        this.partition_colour = partition_colour;
        this.octree_colour = octree_colour;
        this.axis_colour = axis_colour;
        this.interaction_colour = interaction_colour;
    }
}
