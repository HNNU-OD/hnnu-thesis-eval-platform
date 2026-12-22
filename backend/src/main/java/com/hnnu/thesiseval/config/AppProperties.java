package com.hnnu.thesiseval.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String uploadDir = "./data/uploads";
    private String tokenSecret = "hnnu-thesis-eval-dev-secret-change-me-in-production-2027";
    private long tokenExpireHours = 168;
    private Llm llm = new Llm();
    private Regression regression = new Regression();
    private Aigc aigc = new Aigc();
    private Similarity similarity = new Similarity();

    public static class Llm {
        private boolean enabled = false;
        private String baseUrl = "https://api.deepseek.com/v1";
        private String apiKey = "";
        private String model = "deepseek-chat";
        private int maxChars = 18000;
        private int timeoutSeconds = 90;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public int getMaxChars() { return maxChars; }
        public void setMaxChars(int maxChars) { this.maxChars = maxChars; }
        public int getTimeoutSeconds() { return timeoutSeconds; }
        public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    }

    public static class Regression {
        private int minSamples = 5;
        private double ridgeLambda = 0.2;

        public int getMinSamples() { return minSamples; }
        public void setMinSamples(int minSamples) { this.minSamples = minSamples; }
        public double getRidgeLambda() { return ridgeLambda; }
        public void setRidgeLambda(double ridgeLambda) { this.ridgeLambda = ridgeLambda; }
    }

    /** 本地 ONNX 中文 AIGC 检测模型配置（不依赖任何外部服务，模型文件放本地） */
    public static class Aigc {
        private boolean enabled = true;
        private String modelPath = "./models/aigc-zh-v3/model_quantized.onnx";
        private String vocabPath = "./models/aigc-zh-v3/vocab.txt";
        private int maxChunks = 6;
        private int chunkTokens = 384;
        private int strideTokens = 192;
        private int maxChars = 60000;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getModelPath() { return modelPath; }
        public void setModelPath(String modelPath) { this.modelPath = modelPath; }
        public String getVocabPath() { return vocabPath; }
        public void setVocabPath(String vocabPath) { this.vocabPath = vocabPath; }
        public int getMaxChunks() { return maxChunks; }
        public void setMaxChunks(int maxChunks) { this.maxChunks = maxChunks; }
        public int getChunkTokens() { return chunkTokens; }
        public void setChunkTokens(int chunkTokens) { this.chunkTokens = chunkTokens; }
        public int getStrideTokens() { return strideTokens; }
        public void setStrideTokens(int strideTokens) { this.strideTokens = strideTokens; }
        public int getMaxChars() { return maxChars; }
        public void setMaxChars(int maxChars) { this.maxChars = maxChars; }
    }

    /** 本地文字复制比（平台内论文库指纹比对）配置 */
    public static class Similarity {
        private int shingleLength = 13;
        private int minPassageLength = 30;
        private int maxMatches = 5;
        private int maxPassagesPerMatch = 3;
        private int maxPassageChars = 160;

        public int getShingleLength() { return shingleLength; }
        public void setShingleLength(int shingleLength) { this.shingleLength = shingleLength; }
        public int getMinPassageLength() { return minPassageLength; }
        public void setMinPassageLength(int minPassageLength) { this.minPassageLength = minPassageLength; }
        public int getMaxMatches() { return maxMatches; }
        public void setMaxMatches(int maxMatches) { this.maxMatches = maxMatches; }
        public int getMaxPassagesPerMatch() { return maxPassagesPerMatch; }
        public void setMaxPassagesPerMatch(int maxPassagesPerMatch) { this.maxPassagesPerMatch = maxPassagesPerMatch; }
        public int getMaxPassageChars() { return maxPassageChars; }
        public void setMaxPassageChars(int maxPassageChars) { this.maxPassageChars = maxPassageChars; }
    }

    public String getUploadDir() { return uploadDir; }
    public void setUploadDir(String uploadDir) { this.uploadDir = uploadDir; }
    public String getTokenSecret() { return tokenSecret; }
    public void setTokenSecret(String tokenSecret) { this.tokenSecret = tokenSecret; }
    public long getTokenExpireHours() { return tokenExpireHours; }
    public void setTokenExpireHours(long tokenExpireHours) { this.tokenExpireHours = tokenExpireHours; }
    public Llm getLlm() { return llm; }
    public void setLlm(Llm llm) { this.llm = llm; }
    public Regression getRegression() { return regression; }
    public void setRegression(Regression regression) { this.regression = regression; }
    public Aigc getAigc() { return aigc; }
    public void setAigc(Aigc aigc) { this.aigc = aigc; }
    public Similarity getSimilarity() { return similarity; }
    public void setSimilarity(Similarity similarity) { this.similarity = similarity; }
}