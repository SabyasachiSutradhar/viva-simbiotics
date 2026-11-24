package simbiotics.utils.json;

import com.owlike.genson.Genson;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.library.world.World2D;
import simbiotics.library.world.World3D;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iLink;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.loader.parsers.JSONBuffer;
import simbiotics.core.engine.Constants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 08/11/17.
 */
public class JSONBuilder {
    public static <T> Object generateData(HashMap<String, T> map, String definition_id) throws Exception {
        if(map == null)
            return new HashMap<>();

        ArrayList<Object> list = new ArrayList<>();
        for(Map.Entry<String, T> entry : map.entrySet()){
            String id = entry.getKey();
            T obj = entry.getValue();
            HashMap data = new HashMap<>();
            data.put("id", id);
            data.put("data", JSONPipe.getJSONData(obj));

            list.add(data);
        }
        HashMap<String, Object> initial_data = new HashMap<>();
        initial_data.put("id", definition_id);
        initial_data.put("data", list);
        return initial_data;
    }

    public static Object generateConstantsData(){
        ArrayList<Object> state_data_list = new ArrayList<>();
        HashMap<String, Object> state_data = new HashMap<>();

        for(Map.Entry<String, Double> constant : Constants.getConstants().entrySet()){
            HashMap constant_id_obj = new HashMap();
            constant_id_obj.put("id", constant.getKey());
            constant_id_obj.put("data", constant.getValue());
            state_data_list.add(constant_id_obj);
        }

        state_data.put("id", "constants");
        state_data.put("data", state_data_list);
        return state_data;
    }

    public static Object generateChemicalData() throws Exception{
        ArrayList<Object> chemical_list = new ArrayList<>();

        for(Chemical chemical : World.getInstance().getChemicals()){
            if(!chemical.isDiffusable())
                continue;
            HashMap chemical_obj = new HashMap<>();
            chemical_obj.put("id", chemical.getChemicalId());
            chemical_obj.put("data", JSONPipe.getJSONData(chemical));

            chemical_list.add(chemical_obj);

        }
        HashMap<String, Object> chemical_data = new HashMap<>();
        chemical_data.put("id", "chemicals");
        chemical_data.put("data", chemical_list);
        return chemical_data;
    }

    public static Object generateDrawerData() throws Exception{
        ArrayList<Object> initial_list = new ArrayList<>();

        for(Drawer drawer : World.getInstance().getModel().getDrawers()){
            if(!Library.getDrawerMap().containsKey(drawer.getID()))
                continue;
            HashMap initial_obj = new HashMap<>();
            initial_obj.put("id", drawer.getID());
            initial_obj.put("data", JSONPipe.getJSONData(drawer));
            initial_list.add(initial_obj);
        }
        HashMap<String, Object> initial_data = new HashMap<>();
        initial_data.put("id", "drawers");
        initial_data.put("data", initial_list);
        return initial_data;
    }

    public static Object generateSpeciesData(){
        ArrayList<Object> species_data_list = new ArrayList<>();

        for(String species_id : World.getInstance().getCellSpecies()){
            CellSpecies cell_species = (CellSpecies) World.getInstance().getCellTemplate(species_id);
            HashMap species = new HashMap();
            species.put("id", "species_id");
            species.put("data", species_id);

            HashMap morphology = new HashMap();
            morphology.put("id", "morphology_id");
            morphology.put("data", cell_species.morphology_id);

            ArrayList module_list = new ArrayList<>();
            for(iBehaviour behaviour : cell_species.getBehaviours()){
                HashMap module_list_behaviour = new HashMap();
                module_list_behaviour.put("id", behaviour.getBehaviourId());
                module_list_behaviour.put("data", new ArrayList<>());
                module_list.add(module_list_behaviour);
            }
            HashMap modules = new HashMap();
            modules.put("id", "the_behaviours");
            modules.put("data", module_list);

            ArrayList links_list = new ArrayList<>();
            for(iLink behaviour : cell_species.getLinks()){
                HashMap module_list_behaviour = new HashMap();
                module_list_behaviour.put("id", behaviour.getLinkId());
                module_list_behaviour.put("data", new ArrayList<>());
                links_list.add(module_list_behaviour);
            }
            HashMap links = new HashMap();
            links.put("id", "the_links");
            links.put("data", links_list);


            ArrayList state_list = new ArrayList<>();
            for(iState behaviour : cell_species.getStates()){
                HashMap module_list_behaviour = new HashMap();
                module_list_behaviour.put("id", behaviour.getStateId());
                module_list_behaviour.put("data", new ArrayList<>());
                state_list.add(module_list_behaviour);
            }
            HashMap states = new HashMap();
            states.put("id", "the_states");
            states.put("data", state_list);

            HashMap r = new HashMap();
            r.put("id", "r");
            r.put("data", cell_species.getColor().getRed());
            HashMap g = new HashMap();
            g.put("id", "g");
            g.put("data", cell_species.getColor().getGreen());
            HashMap b = new HashMap();
            b.put("id", "b");
            b.put("data", cell_species.getColor().getBlue());
            HashMap a = new HashMap();
            a.put("id", "a");
            a.put("data", cell_species.getColor().getAlpha());
            ArrayList colour_data = new ArrayList();
            colour_data.add(r);
            colour_data.add(g);
            colour_data.add(b);
            colour_data.add(a);

            HashMap colour = new HashMap();
            colour.put("id", "colour");
            colour.put("data", colour_data);

            ArrayList<Object> species_obj_data_list = new ArrayList<>();
            species_obj_data_list.add(species);
            species_obj_data_list.add(morphology);
            species_obj_data_list.add(modules);
            species_obj_data_list.add(states);
            species_obj_data_list.add(links);
            species_obj_data_list.add(colour);

            HashMap<String, Object> species_obj = new HashMap<>();
            species_obj.put("id", species_id);
            species_obj.put("data", species_obj_data_list);
            species_data_list.add(species_obj);
        }

        HashMap<String, Object> species_data = new HashMap<>();
        species_data.put("id", "species");
        species_data.put("data", species_data_list);

        return species_data;
    }

    public static Object generateForceData() throws Exception{
        ArrayList<Object> force_data_list = new ArrayList<>();

        for(PhysicalForce force : World.getInstance().getModel().getPhysics().getForces()){
            HashMap<String, Object> force_obj = new HashMap<>();
            force_obj.put("id", force.getID());
            force_obj.put("data", JSONPipe.getJSONData(force));
            force_data_list.add(force_obj);
        }

        HashMap<String, Object> force_data = new HashMap<>();
        force_data.put("id", "forces");
        force_data.put("data", force_data_list);

        return force_data;
    }

    public static Object generateBoundaryData() throws Exception{
        ArrayList<Object> boundary_data_list = new ArrayList<>();

        BoundaryCondition[][] conditions = World.getInstance().getBoundaryConditions();

        ArrayList<String> ids = new ArrayList<>();
        for(int i = 0; i < conditions.length; i++){
            for(int j = 0; j < conditions[i].length; j++){
                BoundaryCondition boundary = conditions[i][j];

                if(boundary.getID().equals("inactive"))
                    continue;

                HashMap<String, Object> boundary_obj = new HashMap<>();

                // generate the id for the boundary (its ID + a number if there are multiple instances of it)
                String the_id = resolveName(boundary, ids);

                // store the ids so name is overwritten
                ids.add(the_id);

                ArrayList the_data = JSONPipe.getJSONData(boundary);
                boundary_obj.put("id", the_id);
                boundary_obj.put("data", the_data);
                boundary_data_list.add(boundary_obj);
            }
        }

        HashMap<String, Object> boundary_data = new HashMap<>();
        boundary_data.put("id", "boundaries");
        boundary_data.put("data", boundary_data_list);

        return boundary_data;
    }

    public static String resolveName(BoundaryCondition boundary, ArrayList<String> ids){
        String the_id = boundary.getID();
        for(String an_id : ids){
            if(the_id.equals(an_id)){
                if(the_id.contains("_")){
                    int number = Integer.valueOf(the_id.split("_")[1]) + 1;
                    the_id = the_id.split("_")[0] + "_" + number;
                }else{
                    the_id += "_0";
                }
            }
        }
        return the_id;
    }


    public static Object generateWorldData() throws Exception{

        ArrayList<Object> world_data_list = new ArrayList<>();

        PhysicsSolver physics = World.getInstance().getPhysicsSolver();
        if(physics.is2D()){
            double[] max_bounds = World.getInstance().getMaxBounds();
            max_bounds[physics.getAxis().ordinal()] = 0;
            double[] values = new double[2];
            int n = 0;
            for(double bound : max_bounds)
                if(bound != 0)
                    values[n++] = bound;

            HashMap<String, Object> world_2d = new HashMap<>();
            world_2d.put("id", "2D_world");
            world_2d.put("data", JSONPipe.getJSONData(new World2D(2*values[0], 2*values[1])));
            world_data_list.add(world_2d);
        }else{
            double[] max_bounds = World.getInstance().getMaxBounds();
            HashMap<String, Object> world_3d = new HashMap<>();
            world_3d.put("id", "3D_world");
            world_3d.put("data", JSONPipe.getJSONData(new World3D(2*max_bounds[0], 2*max_bounds[1], 2*max_bounds[2])));
            world_data_list.add(world_3d);
        }
        HashMap<String, Object> world_data = new HashMap<>();
        world_data.put("id", "world");
        world_data.put("data", world_data_list);

        return world_data;
    }

    public static String generateJSONFromModel() throws Exception{
        JSONBuffer buffer = new JSONBuffer();

        String model_id = "model";
        ArrayList<Object> model_data = new ArrayList<>();

        model_data.add(generateWorldData());
        model_data.add(generateBoundaryData());
        model_data.add(generateData(World.getInstance().getSurfacePropertyMap(), "surface_properties"));
        model_data.add(generateForceData());
        model_data.add(generateChemicalData());
        model_data.add(generateData(World.getInstance().getInteractionMap(), "interactions"));
        model_data.add(generateData(World.getInstance().getInteractionMechanismMap(), "interaction_mechanisms"));
        model_data.add(generateData(World.getInstance().getStates(), "states"));
        model_data.add(generateData(World.getInstance().getLinks(), "links"));
        model_data.add(generateData(World.getInstance().getConditions(), "conditions"));
        model_data.add(generateData(World.getInstance().getActions(), "actions"));
        model_data.add(generateData(World.getInstance().getMorphologies(), "morphologies"));
        model_data.add(generateData(World.getInstance().getCellBehaviours(), "behaviours"));
        model_data.add(generateSpeciesData());
        model_data.add(generateData(World.getInstance().getInitialConditions(), "initial_conditions"));
        model_data.add(generateData(World.getInstance().getDevices(), "devices"));
        model_data.add(generateData(World.getInstance().getExporters(), "exporters"));
        model_data.add(generateData(World.getInstance().getSchedules(), "schedules"));
        model_data.add(generateDrawerData());
        model_data.add(generateConstantsData());
        //model_data.add(generateSystemsData());

        // Set the json model buffer objects id and data
        buffer.id = model_id;
        buffer.data = model_data;

        // serialise to json string and return it
        return new Genson().serialize(buffer);
    }
}
