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
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 14/07/15.
 */
public class DNA_branch_prototype6_diffusion extends Model {
    public static void main(String[] args){
        initialise(DNA_branch_prototype6_diffusion.class);
    }

    double world_x = 100;
    double world_y = 50;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 20.0);
        SimbioticsConfig.verlet_update = 10;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsComplete(), new AngularBonds(1.5), new Brownian(4.9), new Interactions(), new Friction(2)));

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

        molecule_geometry.addGeometry(sphere, new Position(2.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-2.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 2.0), new Position(0.0, 0.0, 1.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -2.0), new Position(0.0, 0.0, -1.0));

        molecule_geometry.addGeometry(sphere, new Position(3.0, 0.0, 0.2), new Position(2.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-3.0, 0.0, 0.2), new Position(-2.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 3.0), new Position(0.0, 0.0, 2.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -3.0), new Position(0.0, 0.0, -2.0));


        // ADHESION
        defineBindingSite(new BindingSite("e"));
        defineInteraction(new SpecificInteraction("e", new Pair("e", "e"), new SpringMechanism(40, 100)));
        defineCellBehaviour(new CellAdhesion("e"), "adhesion", "adhesion_e");


        ///// SPECIES /////
        defineCellSpecies(new CellSpecies("branch", new Color(103, 150, 220, 200), molecule_geometry));
        defineCellSpecies(new CellSpecies("e", new Color(70, 128, 220, 200), sphere, "adhesion_e"));

        //defineCellAtPosition("branch", new double[]{0.0, 0.0, 0.0}, "c1");
        definePopulationInCircleNoOverlaps(new Pair("branch", 40), new Pair(40.0, new Double[]{0.0, 0.0, 0.0}), 6);

        /*defineCellAtPosition("e", new double[]{4.0, 0.0, 0.2});
        defineCellAtPosition("e", new double[]{-4.0, 0.0, 0.2});
        defineCellAtPosition("e", new double[]{0.0, 0.0, 4.0});
        defineCellAtPosition("e", new double[]{0.0, 0.0, -4.0});*/
    }

    public Geometry getGeometryAtPosition(ArrayList<Geometry> geometries, double[] position){
        for(Geometry geometry : geometries)
            if(Maths.areEquivalent(geometry.getMassLocation(), position))
                return geometry;
        return null;
    }

    HashMap<Geometry, double[]> to_connect = new HashMap<>();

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

        }
    }

    int x = 0;

    public void prestep(){
        if(x++ == 0){
            for(iAgent cell : World.getInstance().getCellList())
                addEs(cell);

            for(Map.Entry<Geometry, double[]> connection : to_connect.entrySet()){
                iAgent cell = World.getInstance().spawnCell("e", connection.getValue());

                System.out.println(connection.getKey() + " , " + connection.getValue().toString());
                Geometry geometry = connection.getKey();
                Geometry other_geometry = cell.getGeometry();

                PhysicalBond spring = new PhysicalBond(geometry, other_geometry, new SpringMechanism(100));
                spring.bond_type = "internal_bond";
                geometry.addPhysicalBond(spring);
                other_geometry.addPhysicalBond(spring);
            }
        }
    }


}
