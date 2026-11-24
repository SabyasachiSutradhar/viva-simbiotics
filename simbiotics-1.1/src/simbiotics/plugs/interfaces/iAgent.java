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

package simbiotics.plugs.interfaces;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.States;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;

/**
 * Created by jonny on 28/01/16.
 */
public interface iAgent {

    /** Get the Geometry of the cell **/
    iBody getBody();
    Geometry getGeometry();
    ArrayList<Geometry> getFullBody();
    String getAgentType();

    iState getState(String state_id);

    <T> T getCellModuleCasted(String module_id);

    double[] getPosition();

    Collection<iBehaviour> getCellModules();

    double getRadiusOfActiveBiomass();
    double getVolumeOfActiveBiomass();

    iAgent divide();

    void setColor(Color colour);

    int getID();

    States getStates();

    iBehaviour getCellModule(String behaviour_id);
    iBehaviour getCellModuleByKey(String behaviour_key);
    <T> T getCellModuleByKeyCasted(String behaviour_key);

    void run();

    void kill();

    void addStateIfNotThere(ArrayList<iState> states);
    void addStateIfNotThere(ArrayList<iState> states, String state_type);

    Collection<iState> getStatesList();

    double getCreationTime();

    void installAllWorldChemicals();
}
