/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.library.structures.BacterialFlux;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.visualisation.graphics.drawers.ChemicalDrawer;
import simbiotics.library.devices.bactostat.Bactostat;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class Model11_BoundaryInterfaces extends Model {
    public static void main(String[] args){
        initialise(Model11_BoundaryInterfaces.class);
    }

    public void build() {

        // define the world domain size to be 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the world Z and X boundaries to be cyclical
        defineBoundary(Axis.Z, new CyclicalBoundary());
        defineBoundary(Axis.X, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(3));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the chemical/substance species, oxygen, with diffusion rate and degradation rate specified
        defineChemicalSpecies(new Chemical("oxygen", 50, 0.5));

        // define two bacterial species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.2)));

        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("oxygen", 0.01));

        // set up the fluxes used for the bactostat
        ArrayList<BacterialFlux> bacteria_flux = new ArrayList<>();
        bacteria_flux.add(new BacterialFlux("species_a", 0.6));
        bacteria_flux.add(new BacterialFlux("species_b", 0.4));

        // set up the chemostat and bactostat devices with their respective fluxes
        defineDevice(new Chemostat(chemical_flux, new EnvironmentInterface(Axis.Y, AxisFace.MIN)), "chemostat");
        defineDevice(new Bactostat(bacteria_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "bactostat");

        // define a drawer which visualises oxygen in the chemical field
        defineDrawer(new ChemicalDrawer("oxygen"));
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("/home/jonny/desktop/json_model.json");
        }
    }
}
