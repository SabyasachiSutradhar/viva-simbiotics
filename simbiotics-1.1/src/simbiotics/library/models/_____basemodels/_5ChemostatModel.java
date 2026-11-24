/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models._____basemodels;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.visualisation.graphics.drawers.ChemicalDrawer;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class _5ChemostatModel extends Model {
    public static void main(String[] args){
        initialise(_5ChemostatModel.class);
    }

    public void build() {
        SimbioticsConfig.profiling = false;
        defineWorldSize(20, 40, 20);
        defineBoundary(Axis.Y, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"surface_site"}))));
        defineBoundary(Axis.X, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"surface_siteb"}))));
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 50, 0.5));
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));
        defineInteraction(new SpecificInteraction("adhesion1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(50, 0.1)));
        defineInteraction(new SpecificInteraction("adhesion2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 0.1)));
        defineInteraction(new SpecificInteraction("adhesion3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 0.1)));
        defineInteraction(new SpecificInteraction("adhesion4", new Pair("adhesin_b", "surface_site"), new SpringMechanism(100, 100)));
        defineInteraction(new SpecificInteraction("adhesion5", new Pair("adhesin_a", "surface_siteb"), new SpringMechanism(100, 100)));
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(2.0), "aggregate_b"));
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("oxygen", 0.01));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.Y, AxisFace.MIN)), "chemostat");
        definePopulation("species_a", 1);
        definePopulation("species_b", 1);
        defineDrawer(new ChemicalDrawer("oxygen"));
        //installDevice(new Camera("/home/jonny/video1.avi", 0, 1000, 2), "camera");
    }
}
