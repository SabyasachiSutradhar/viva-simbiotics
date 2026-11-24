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

package simbiotics.core.model;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.Device;
import simbiotics.plugs.base.States;
import simbiotics.plugs.interfaces.*;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.base.Links;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.utils.logic.network.Transitions;
import simbiotics.library.structures.NetworkData;
import simbiotics.utils.tools.model_encoding.CellEncoding;

import java.awt.*;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 04/11/15.
 */
public class ModelData {
    public static HashMap<String, Double> constants = new HashMap<>();
    private static double[] world = new double[3];

    public static void setWorld(double[] dimensions){
        world[0] = dimensions[0];
        world[1] = dimensions[1];
        world[2] = dimensions[2];
    }

    public static void setWorld(double x, double y, double z){
        world[0] = x;
        world[1] = y;
        world[2] = z;
    }

    public static double[] getWorld(){
        return world;
    }
    public static BoundaryCondition[] boundary_conditions = new BoundaryCondition[3];
    public static HashMap<String, BoundaryCondition> boundary_map = new HashMap<>();
    public static HashMap<String, iMorphology> morphology_map = new HashMap<>();
    public static HashMap<String, String> species_morphologies = new HashMap<>();
    public static ArrayList<String> species_list = new ArrayList<>();
    public static HashMap<String, iInitialCondition> initial_conditions = new HashMap<>();
    public static HashMap<String, iSurfaceProperty> surface_properties = new HashMap<>();
    public static HashMap<String, CellEncoding> species_encodings = new HashMap<>();
    public static HashMap<String, String[]> species_states = new HashMap<>();
    public static HashMap<String, String[]> species_links = new HashMap<>();
    public static HashMap<String, String> species_shapes = new HashMap<>();
    public static HashMap<String, Double> species_radius = new HashMap<>();
    public static HashMap<String, String> species_internals = new HashMap<>();
    public static HashMap<String, Integer> species_populations = new HashMap<>();
    public static HashMap<String, String[]> species_modules = new HashMap<>();
    public static HashMap<String, ArrayList> species_modules_data = new HashMap<>();
    public static HashMap<String, iBehaviour> modules_map = new HashMap<>();
    public static HashMap<String, String> modules_id_map = new HashMap<>();
    public static ArrayList<String> forces = new ArrayList<>();
    public static HashMap<String, Double> force_template = new HashMap<>();
    public static HashMap<String, PhysicalForce> forces_map = new HashMap<>();
    public static HashMap<String, Chemical> chemicals = new HashMap<>();
    public static HashMap<String, Drawer> drawers = new HashMap<>();
    public static ArrayList<String> binding_sites = new ArrayList<>();
    public static HashMap<String, iInteraction> interactions = new HashMap<>();
    public static HashMap<String, Action> actions = new HashMap<>();
    public static HashMap<String, Condition> conditions = new HashMap<>();
    public static HashMap<String, iInteractionMechanism> interaction_mechanisms = new HashMap<>();
    public static HashMap<String, String> systems_map = new HashMap<>();
    public static HashMap<String, Geometry> geometry_map = new HashMap<>();
    public static HashMap<String, PhysicsSolver> physics_map = new HashMap<>();
    public static HashMap<String, CollisionSolver> collisions_map = new HashMap<>();
    public static HashMap<String, DiffusionSolver> diffusion_map = new HashMap<>();
    public static HashMap<String, Exporter> exporters_map = new HashMap<>();
    public static HashMap<String,  Device> devices_map = new HashMap<>();
    public static HashMap<String, iSchedule> schedule_map = new HashMap<>();
    public static HashMap<String, Color> species_colours = new HashMap<>();
    public static HashMap<String, States> states = new HashMap<>();
    public static HashMap<String, Transitions> transitions = new HashMap<>();
    public static HashMap<String, NetworkData> networks = new HashMap<>();
    public static HashMap<String, Links> links = new HashMap<>();
    public static HashMap<String, iState> state_map = new HashMap<>();
    public static HashMap<String, iLink> link_map = new HashMap<>();

    public static String print() {
        StringBuilder result = new StringBuilder();
        String newLine = System.getProperty("line.separator");

        result.append(ModelData.class.getName());
        result.append( " Object {" );
        result.append(newLine);

        //determine fields declared in this class only (no fields of superclass)
        Field[] fields = ModelData.class.getDeclaredFields();

        //print field names paired with their values
        for ( Field field : fields  ) {
            result.append("  ");
            try {
                result.append( field.getName() );
                result.append(": ");
                //requires access to private field:
                result.append( field.get(ModelData.class) );
            } catch ( IllegalAccessException ex ) {
                System.out.println(ex);
            }
            result.append(newLine);
        }
        result.append("}");

        return result.toString();
    }
}

