# ShopAssist RAG chatbot

Local Spring Boot port of the lecture app in `lecture-4/rag-based-chatbot`.

You ask about products in `data/data.json`. The app embeds that catalog on this machine, retrieves the 3 closest products, stuffs them into the prompt, and asks Gemini to answer from that context.

Embeddings never leave the machine. Gemini is called only for the final answer.

## What runs where

Phase 1, once at startup:

1. Read `data/data.json` (`ProductCatalog`). The file is the lecture catalog: 30 products.
2. Turn each product into one document. The text is the lecture template: name, brand, category, description, price, rating, tags. Each product is one chunk because the product text is short.
3. Tokenize with the BERT WordPiece vocabulary for `Xenova/all-MiniLM-L6-v2` (`BertWordPieceTokenizer`). Max length is 256, then `[CLS]` and `[SEP]`.
4. Run the ONNX model locally (`MiniLmEmbedder`). Mean-pool the token vectors and L2-normalize. Each product becomes a 384-number vector.
5. Keep those vectors in memory (`InMemoryVectorStore`).

Phase 2, every question, `POST /api/chat`:

1. Embed the question with the same model.
2. Cosine-compare it with every product vector and keep the top 3. The lecture uses HNSWLib for this search, with cosine similarity and `k: 3`. HNSW is an approximate index. This catalog has 30 products, so the app compares every vector and returns the true top 3.
3. Stuff those 3 documents into the lecture system prompt (`PromptBuilder`), separated by a blank line.
4. Send that system prompt plus the question to `gemini-3.5-flash-lite` at temperature `0.3` (`GeminiClient`). The lecture used `gemini-2.5-flash`. That model now returns 404 for new API keys and names `gemini-3.5-flash-lite` as the replacement.
5. Return `{ "answer", "sources" }`. `sources` is the retrieved context, so you can see what the model was given.

The server starts listening before the index is finished. Until then, `/api/chat` returns 503 with `RAG system is still initializing. Please try again in a moment.`

## Run

This project is Java 8 bytecode. The commands below use the JDK already selected on this machine: Amazon Corretto 8 (`~/.sdkman/candidates/java/current`, currently 8.0.472). Corretto 11 is also installed and can compile it.

From this folder:

```bash
cp .env.example .env
```

Edit `.env` and set `GOOGLE_API_KEY` to a key from [Google AI Studio](https://aistudio.google.com/apikey). `GEMINI_API_KEY` is accepted as a fallback. The file is not committed.

The embedding model is already downloaded to `models/all-MiniLM-L6-v2/model.onnx` (about 86 MB, from `Xenova/all-MiniLM-L6-v2`). If that file is missing, the first startup downloads it.

```bash
chmod +x run.sh scripts/java-trust.sh
./run.sh
```

`./run.sh` selects Amazon Corretto from `JAVA_HOME`, or sdkman `current` when `JAVA_HOME` is empty. It also builds `.truststore/cacerts` for Java. curl on this Mac already trusts the Zscaler certificate that signs HTTPS here. The JDK trust store does not, so Maven and Gemini would fail with `PKIX path building failed` until that chain is added. The trust store stays on this machine and is gitignored.

Or, with the same JDK:

```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/current"
export PATH="$JAVA_HOME/bin:$PATH"
source scripts/java-trust.sh
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). If that port is already taken, start on another one:

```bash
SERVER_PORT=8081 ./run.sh
```

The header stays on **Indexing** until all 30 products are embedded, then **Online · 30 products**. Ask something the catalog can answer, for example: `Which mascara lengthens lashes?` or `Do you have Chanel perfume?`

Under each answer, open **Retrieved context** to see the 3 product documents and their cosine scores. That is the cheat sheet the model answered from.

Optional environment variables:

- `GEMINI_MODEL` overrides `gemini-3.5-flash-lite`
- `server.port` is 8080 in `src/main/resources/application.yml`

## API

`GET /api/status`

```json
{
  "ready": true,
  "productCount": 30,
  "topK": 3,
  "embeddingModel": "Xenova/all-MiniLM-L6-v2",
  "message": "Chatbot ready for queries."
}
```

`POST /api/chat`

```json
{ "message": "Which mascara lengthens lashes?" }
```

```json
{
  "answer": "...",
  "sources": [
    {
      "id": 1,
      "title": "Essence Mascara Lash Princess",
      "category": "beauty",
      "score": 0.72,
      "text": "Product Name: ..."
    }
  ]
}
```

Empty body or a blank `message` returns 400 `Message is required`. A missing API key returns 503. A Gemini HTTP error returns 502 and includes the status Gemini sent back.

## Tests

```bash
source scripts/java-trust.sh
mvn test
```

That checks the document template, the BERT token ids for `hello world`, cosine similarity, and a real retrieval: a mascara question should rank the mascara first, and a Chanel question should rank a Chanel or fragrance product first.
