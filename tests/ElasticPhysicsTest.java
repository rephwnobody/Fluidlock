package dev.saffet.fluidlock;

public final class ElasticPhysicsTest {
    static void check(boolean test,String label){
        if(!test)throw new AssertionError(label);
    }
    public static void main(String[] args){
        for(float limit:new float[]{0.01f,4,12,20,100}){
            check(ElasticPhysics.pull(0,limit)==0f,"center");
            check(ElasticPhysics.pull(1,0)==0f,"disabled");
            float previous=0;
            for(int step=1;step<=1000;step++){
                float position=ElasticPhysics.pull(step*.25f,limit);
                check(position>=previous && position<=limit,"bounded monotonically increasing pull");
                previous=position;
            }
            check(ElasticPhysics.pull(1e7f,limit)>.99f*limit,"saturates without unbounded motion");
        }
        check(ElasticPhysics.settle(0)==1f,"starts at current position");
        check(ElasticPhysics.settle(1)==0f,"finishes at center");
        check(ElasticPhysics.settle(.32f)<0f,"spring overshoot");
        check(ElasticPhysics.length(3,4)==5f,"direction normalized via magnitude");
        for(int step=0;step<=1000;step++){
            float y=ElasticPhysics.settle(step*.001f);
            check(Float.isFinite(y) && y>=-.2f && y<=1f,"safe spring envelope");
        }
        System.out.println("ElasticPhysics: all checks passed");
    }
}
