import weka.core.*;
import weka.core.converters.ConverterUtils.DataSource;
import weka.filters.*;
import weka.filters.unsupervised.attribute.*;
import weka.classifiers.*;
import weka.classifiers.meta.FilteredClassifier;
import weka.classifiers.trees.J48;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Entrenamiento por usuario; selección solo en validación, test reservado. */
public class EntrenarAgentes {
  static Instances read(Path p) throws Exception {
    Instances data=DataSource.read(p.toString()); data.setClassIndex(data.numAttributes()-1); return data;
  }
  static NumericCleaner range(String index, double min, double max) throws Exception {
    NumericCleaner f=new NumericCleaner();
    f.setOptions(Utils.splitOptions("-R "+index+" -min "+min+" -min-default NaN -max "+max+" -max-default NaN"));
    return f;
  }
  static FilteredClassifier build(int minimum) throws Exception {
    Remove ids=new Remove(); ids.setAttributeIndices("1,9");
    MultiFilter filters=new MultiFilter();
    // Límites del simulador documentado, no estimaciones extraídas de test.
    filters.setFilters(new Filter[]{ids,range("4",0,100),range("8",3,1200),
      range("9",-80,180),range("12",0,Double.MAX_VALUE),new ReplaceMissingValues()});
    J48 tree=new J48(); tree.setMinNumObj(minimum); tree.setConfidenceFactor(0.25f); tree.setUseLaplace(true);
    FilteredClassifier model=new FilteredClassifier(); model.setFilter(filters); model.setClassifier(tree); return model;
  }
  static double macro(Evaluation e) {double s=0;for(int i=0;i<3;i++)s+=e.fMeasure(i);return s/3;}
  public static void main(String[] args) throws Exception {
    Path base=Path.of(args[0]), out=base.resolve("evaluacion"); Files.createDirectories(out);
    Instances train=read(base.resolve("particiones/train.arff"));
    Instances validation=read(base.resolve("particiones/validation.arff"));
    if(!train.equalHeaders(validation))throw new IllegalStateException(train.equalHeadersMsg(validation));
    int selected=0; double best=-1; FilteredClassifier chosen=null;
    StringBuilder candidates=new StringBuilder("min_hoja,macro_f1_validacion,exactitud_validacion\n");
    for(int minimum:new int[]{2,20,100}) {
      FilteredClassifier model=build(minimum); model.buildClassifier(train);
      Evaluation evaluation=new Evaluation(train); evaluation.evaluateModel(model,validation);
      double score=macro(evaluation);
      candidates.append(minimum+","+score+","+evaluation.pctCorrect()/100+"\n");
      System.out.println("Validacion M="+minimum+" macroF1="+score);
      if(score>best){best=score;selected=minimum;chosen=model;}
    }
    Files.writeString(out.resolve("seleccion_validacion.csv"),candidates.toString());
    SerializationHelper.write(out.resolve("perfil_aprendiz.model").toString(),chosen);
    Files.writeString(out.resolve("modelo.txt"),chosen.toString());
    Files.writeString(out.resolve("cabecera.arff"),new Instances(train,0).toString());
    // Test se carga únicamente después de cerrar selección y guardar modelo.
    Instances test=read(base.resolve("particiones/test.arff"));
    if(!train.equalHeaders(test))throw new IllegalStateException(train.equalHeadersMsg(test));
    Classifier loaded=(Classifier)SerializationHelper.read(out.resolve("perfil_aprendiz.model").toString());
    Evaluation evaluation=new Evaluation(train);
    int identical=0;
    try(PrintWriter csv=new PrintWriter(out.resolve("predicciones_test.csv").toFile(),"UTF-8")) {
      csv.println("user_id,simulacion_id,real,prediccion,p_apto,p_bloqueo,p_exceso");
      for(Instance instance:test) {
        // El valor real no se entrega al clasificador en inferencia.
        Instance unknown=(Instance)instance.copy(); unknown.setDataset(test); unknown.setClassMissing();
        double[] p=loaded.distributionForInstance(unknown);
        double[] original=chosen.distributionForInstance(unknown);
        if(!Arrays.equals(p,original))throw new IllegalStateException("Serializacion altera prediccion");
        identical++;
        evaluation.evaluateModelOnceAndRecordPrediction(p,instance);
        csv.println(instance.stringValue(0)+","+instance.stringValue(8)+","+instance.stringValue(test.classIndex())+","+
          test.classAttribute().value(Utils.maxIndex(p))+","+p[0]+","+p[1]+","+p[2]);
      }
    }
    Files.writeString(out.resolve("metricas_test.txt"),evaluation.toSummaryString()+"\n"+evaluation.toClassDetailsString()+"\n"+evaluation.toMatrixString());
    StringBuilder metrics=new StringBuilder("clase,precision,recall,f1\n");
    for(int i=0;i<3;i++)metrics.append(test.classAttribute().value(i)+","+evaluation.precision(i)+","+evaluation.recall(i)+","+evaluation.fMeasure(i)+"\n");
    Files.writeString(out.resolve("metricas_clase.csv"),metrics.toString());
    double[][] matrix=evaluation.confusionMatrix();
    double falseAlarm=(matrix[0][1]+matrix[0][2])/Arrays.stream(matrix[0]).sum();
    String json="{\n\"weka\":\""+Version.VERSION+"\",\n\"java\":\""+System.getProperty("java.version")+"\",\n"+
      "\"min_hoja\":"+selected+",\n\"macro_f1_validacion\":"+best+",\n\"macro_f1_test\":"+macro(evaluation)+
      ",\n\"exactitud_test\":"+evaluation.pctCorrect()/100+",\n\"tasa_falso_aviso_apto\":"+falseAlarm+
      ",\n\"filas_test\":"+test.numInstances()+",\n\"predicciones_identicas_tras_recarga\":"+identical+"\n}\n";
    Files.writeString(out.resolve("resumen.json"),json);
    Instances example=new Instances(test,0);Instance first=(Instance)test.instance(0).copy();example.add(first);example.instance(0).setClassMissing();
    Files.writeString(out.resolve("ejemplo_inferencia.arff"),example.toString());
    System.out.println(json);
  }
}
