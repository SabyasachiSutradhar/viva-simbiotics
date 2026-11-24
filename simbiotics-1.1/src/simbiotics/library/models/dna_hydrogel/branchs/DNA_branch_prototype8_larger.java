/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.dna_hydrogel.branchs;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.WorldTemperature;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models._ding.TimeSeriesSampler;
import simbiotics.library.models.dna_hydrogel.util.*;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.CollisionsComplete;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;
import simbiotics.utils.tools.Units;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 14/07/15.
 */
public class DNA_branch_prototype8_larger extends Model {
    public static void main(String[] args){
        initialise(DNA_branch_prototype8_larger.class);
    }

    double world_x = 300;
    double world_y = 10;
    double world_z = 300;
    int population = 750;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 20.0);
        SimbioticsConfig.verlet_update = 10;

        Units.setBaseLengthUnit("nm");
        Units.setBaseMassUnit("ng");
        Units.setBaseTimeUnit("us");

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsComplete(), new Brownian(5), new Interactions(), new Friction(5)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());


        // MOLECULE STRUCTURE
        BranchingMorphology molecule_geometry = new BranchingMorphology();
        Sphere sphere = new Sphere(1.0, Color.RED);
        molecule_geometry.addGeometry(sphere, new Position(0.0, 0.0, 0.0), true);

        molecule_geometry.addGeometry(sphere, new Position(1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 1.0), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -1.0), new Position(0.0, 0.0, 0.0));

        molecule_geometry.addGeometry(sphere, new Position(3.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2), "tubular");
        molecule_geometry.addGeometry(sphere, new Position(-3.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2), "tubular");
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 3.0), new Position(0.0, 0.0, 1.0), "tubular");
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -3.0), new Position(0.0, 0.0, -1.0), "tubular");


        // ADHESION
        defineBindingSite(new BindingSite("e"));
        defineInteraction(new SpecificInteraction("e", new Pair("e", "e"), new SpringMechanism(100, 100)));
        CellAdhesion adhesion = new CellAdhesion("e");
        adhesion.max_cell_bonds = 1;
        adhesion.can_bond_to_self = false;
        defineCellBehaviour(adhesion, "cell_adhesion");

        defineCellBehaviour(new CellularProperties(), "property_holder");

        ///// SPECIES /////
        defineCellSpecies(new CellSpecies("branch", new Color(103, 150, 220, 200), molecule_geometry));
        defineCellSpecies(new CellSpecies("e", new Color(70, 128, 220, 200), sphere, "cell_adhesion", "property_holder"));

        //defineCellAtPosition("branch", new double[]{0.0, 0.0, 0.0}, "c1");
        definePopulationInCircleNoOverlaps(new Pair("branch", population), new Pair(world_x/2 - (world_x/10), new Double[]{0.0, 0.0, 0.0}), 6);

        TimeSeriesSampler sampler = new TimeSeriesSampler(1);
        sampler.setEncoder(new DNAConnectivityEncoder());
        defineExporter(sampler, "connectivity");

        Sampler bonded = new Sampler(0.25);
        bonded.addSample(new WorldTemperature());
        bonded.addSample(new DNA_NumberOfBranches());
        bonded.addSample(new DNA_NumberOfBranchesBonded());
        bonded.addSample(new DNA_NumberOfBranchArms());
        bonded.addSample(new DNA_NumberOfBranchArmsBonded());
        defineExporter(bonded, "bonded");

        defineSchedule(new ExportPeriodically(0.25), "export_periodically");

        defineDrawer(new DNACenterDrawer());

       // defineSchedule(new TemperatureSweep(0.01), "temperature");
    }

    public Geometry getGeometryAtPosition(ArrayList<Geometry> geometries, double[] position){
        for(Geometry geometry : geometries)
            if(Maths.areEquivalent(geometry.getMassLocation(), position))
                return geometry;
        return null;
    }

    HashMap<Geometry, double[]> to_connect = new HashMap<>();
    HashMap<Geometry, iAgent> to_connect_to = new HashMap<>();

    public void addEs(iAgent cell){
        ArrayList<Geometry> full_body = cell.getFullBody();
        double[] position = cell.getPosition();

        ArrayList<Position> local_positions = new ArrayList<>();
        local_positions.add(new Position(3.0, 0.0, 0.2));
        local_positions.add(new Position(-3.0, 0.0, 0.2));
        local_positions.add(new Position(-0.0, 0.0, 3.0));
        local_positions.add(new Position(-0.0, 0.0, -3.0));

        ArrayList<Position> child_positions = new ArrayList<>();
        child_positions.add(new Position(4.0, 0.0, 0.2));
        child_positions.add(new Position(-4.0, 0.0, 0.2));
        child_positions.add(new Position(-0.0, 0.0, 4.0));
        child_positions.add(new Position(-0.0, 0.0, -4.0));

        for(int i = 0; i < local_positions.size(); i++){
            Position local_position = local_positions.get(i);
            double[] current_position = Maths.add(position, local_position);
            double[] child_position = Maths.add(position, child_positions.get(i));
            Geometry geometry = getGeometryAtPosition(full_body, current_position);

            to_connect.put(geometry, child_position);
            to_connect_to.put(geometry, cell);

        }
    }

    int x = 0;

    public void prestep(){
        if(x++ == 0){
            for(iAgent cell : World.getInstance().getCellList())
                addEs(cell);

            for(Map.Entry<Geometry, double[]> connection : to_connect.entrySet()){
                iAgent cell = World.getInstance().spawnCell("e", connection.getValue());
                Geometry geometry = connection.getKey();
                Geometry other_geometry = cell.getGeometry();

                PhysicalBond spring = new PhysicalBond(geometry, other_geometry, new SpringMechanism(100));
                spring.bond_type = "internal_bond";
                spring.bond_geometry = "segmented";
                geometry.addPhysicalBond(spring);
                other_geometry.addPhysicalBond(spring);

                CellularProperties property_holder = cell.getCellModuleCasted("property_holder");
                property_holder.addProperty("branch_id", geometry);
            }
        }
    }
}
