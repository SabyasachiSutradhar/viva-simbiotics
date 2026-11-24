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

package simbiotics.utils.tools.deserialisation;

import cx3dp.spacialOrganisation.SpaceNodeRegistry;
import cx3dp.spacialOrganisation.slot.Slot;

import java.util.ArrayList;

/**
 * Created by jonny on 19/02/17.
 */
public class Installer {

    // registry
    private static ArrayList<SpaceNodeRegistry> to_install = new ArrayList<>();
    public static void toInstall(SpaceNodeRegistry space_node_registry){
        to_install.add(space_node_registry);
    }

    // slots
    private static ArrayList<Slot> slots_to_install = new ArrayList<>();
    public static void toInstall(Slot slot){
        slots_to_install.add(slot);
    }

    /** Install all deserialized objects (resolve them by their IDs) **/
    public static void installAll(){
        for(SpaceNodeRegistry registry : to_install)
            registry.install();

        for(Slot slot : slots_to_install)
            slot.install();
    }
}
