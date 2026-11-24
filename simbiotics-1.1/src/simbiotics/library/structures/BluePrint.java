package simbiotics.library.structures;

/**
 * Created by jonny on 10/11/17.
 */
public class BluePrint {
    public Position position;
    public String geometry_id;

    public BluePrint(){}
    public BluePrint(Position position, String geometry_id){
        this.position = position;
        this.geometry_id = geometry_id;
    }

    public BluePrint getCopy(){
        return new BluePrint(position.getCopy(), geometry_id);
    }
}
