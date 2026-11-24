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

package simbiotics.visualisation.styles;

import java.util.ArrayList;

/**
 Created by jonny on 26/07/16. */
public class GUIStyle {
    private ArrayList<String> drawers;

    /** Constructors and copy **/
    public GUIStyle(){}
    public GUIStyle(ArrayList<String> drawers){
        setDrawers(drawers);
    }

    public void addDrawer(String drawer_id){
        if(drawers == null)
            drawers = new ArrayList<>();
        drawers.add(drawer_id);
    }

    public void removeDrawer(String drawer_id){
        drawers.remove(drawer_id);
    }

    public ArrayList<String> getDrawers(){
        return drawers;
    }

    public void setDrawers(ArrayList<String> drawers){
        this.drawers = drawers;
    }
}
