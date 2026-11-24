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

package simbiotics.utils.resolvers;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.util.ArrayList;

/**
 * Utility class which calculates the maximum stable time step at which chemical diffusion can be solved.
 *
 * Created by jonny on 25/01/17.
 */
public class TimeStepResolver {


    /**
     * Calculate the maximum stable time step for a model (based on chemical diffusion and space discretisation)
     *
     * @param model The model containing chemical species and space discretisation
     * @return      The calculated maximum stable time step
     */
    public static double calculateTimeStep(Model model){
        return calculateTimeStep(model.getSimulator().getWorld());
    }


    /**
     * Calculate the maximum stable time step for a world (based on chemical diffusion and space discretisation)
     *
     * @param world The world containing chemical species and space discretisation
     * @return      The calculated maximum stable time step
     */
    public static double calculateTimeStep(World world){
        return calculateTimeStep(world.getChemicals(), world.getLargestGridCellSize());
    }

    /**
     * Calculate the maximum stable time step for a list of chemicals
     *
     * @param chemicals             The list of chemicals
     * @param space_discretisation  The size of a voxel in the spatial discretisation
     * @return                      The calculated maximum stable time step
     */
    public static double calculateTimeStep(ArrayList<Chemical> chemicals, double space_discretisation){

        // get the default time step
        double time_step = Constants.get("TIME_STEP");

        // loop through all of the chemical species, and see if any of them require a larger time step to be stably integrated
        for(Chemical chemical : chemicals)
            time_step = Math.max(time_step, calculateTimeStep(chemical.getDiffusionConstant(), space_discretisation));

        // return the calculated maximum stable time step
        return time_step;
    }

    /**
     * Calculate the maximum stable time step for a list
     * @param diffusion_constant    The diffusion constant of a chemical
     * @param space_discretisation  The size of a voxel in the space discretisation
     * @return                      The calculated maximum stable time step
     */
    public static double calculateTimeStep(double diffusion_constant, double space_discretisation){
        return Math.pow(space_discretisation, 2) / (2 * diffusion_constant);
    }
}
